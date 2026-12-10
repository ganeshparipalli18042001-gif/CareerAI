import json
import os
import re
import secrets
import httpx
from fastapi import FastAPI, HTTPException, UploadFile, File, Header
from pydantic import BaseModel, Field
from .parser import extract_text
from .ats.analyzer import analyze_resume

app = FastAPI(title="CareerAI AI Service", version="0.4.0")

AI_PROVIDER = os.getenv("AI_PROVIDER", "ollama").strip().lower()
OLLAMA_URL = os.getenv("OLLAMA_URL", "http://localhost:11434").rstrip("/")
OLLAMA_MODEL = os.getenv("OLLAMA_MODEL", "llama3.2")
XAI_BASE_URL = os.getenv("XAI_BASE_URL", "https://api.x.ai/v1").rstrip("/")
XAI_API_KEY = os.getenv("XAI_API_KEY")
XAI_MODEL = os.getenv("XAI_MODEL", "grok-4.7")
AI_SERVICE_API_KEY = os.getenv("AI_SERVICE_API_KEY", "")


def verify_internal_api_key(provided_key: str | None) -> None:
    if AI_SERVICE_API_KEY and (not provided_key or not secrets.compare_digest(provided_key, AI_SERVICE_API_KEY)):
        raise HTTPException(status_code=401, detail="Invalid internal service credential.")


class RewriteRequest(BaseModel):
    text: str = Field(min_length=10, max_length=6000)
    instruction: str = Field(
        default="Rewrite professionally for a Java backend resume.",
        max_length=500,
    )


class AtsAnalyzeRequest(BaseModel):
    resumeText: str = Field(min_length=30, max_length=30000)
    jobDescription: str = Field(min_length=80, max_length=20000)


class TailorResumeRequest(BaseModel):
    resumeText: str = Field(min_length=30, max_length=30000)
    jobDescription: str = Field(min_length=80, max_length=20000)


class TailoringSuggestion(BaseModel):
    targetPath: str
    section: str
    originalText: str
    suggestedText: str
    rationale: str
    evidence: str


class TailorResumeResponse(BaseModel):
    suggestions: list[TailoringSuggestion]
    model: str
    provider: str
    requiresUserReview: bool = True


def active_model() -> str:
    return XAI_MODEL if AI_PROVIDER == "xai" else OLLAMA_MODEL


def extract_xai_output(data: dict) -> str:
    direct_text = data.get("output_text")
    if isinstance(direct_text, str) and direct_text.strip():
        return direct_text.strip()

    parts = []
    for item in data.get("output", []):
        if item.get("type") != "message":
            continue
        for content in item.get("content", []):
            if content.get("type") in ("output_text", "text"):
                value = content.get("text")
                if isinstance(value, str) and value.strip():
                    parts.append(value.strip())
    return "\n".join(parts).strip()


async def generate_text(prompt: str) -> str:
    if AI_PROVIDER == "xai":
        if not XAI_API_KEY:
            raise HTTPException(
                status_code=503,
                detail="xAI is selected but XAI_API_KEY is not configured.",
            )
        try:
            async with httpx.AsyncClient(timeout=90) as client:
                response = await client.post(
                    f"{XAI_BASE_URL}/responses",
                    headers={"Authorization": f"Bearer {XAI_API_KEY}"},
                    json={"model": XAI_MODEL, "input": prompt, "store": False},
                )
                response.raise_for_status()
                result = extract_xai_output(response.json())
                if not result:
                    raise HTTPException(status_code=502, detail="xAI returned an empty response.")
                return result
        except httpx.ConnectError as exc:
            raise HTTPException(status_code=503, detail="Could not connect to the xAI API.") from exc
        except httpx.TimeoutException as exc:
            raise HTTPException(status_code=504, detail="The xAI request timed out.") from exc
        except httpx.HTTPStatusError as exc:
            raise HTTPException(
                status_code=502,
                detail=f"xAI returned HTTP {exc.response.status_code}.",
            ) from exc

    if AI_PROVIDER == "ollama":
        try:
            async with httpx.AsyncClient(timeout=90) as client:
                response = await client.post(
                    f"{OLLAMA_URL}/api/generate",
                    json={"model": OLLAMA_MODEL, "prompt": prompt, "stream": False},
                )
                response.raise_for_status()
                return response.json().get("response", "").strip()
        except httpx.ConnectError as exc:
            raise HTTPException(status_code=503, detail="Ollama is not running or OLLAMA_URL is unreachable.") from exc
        except httpx.TimeoutException as exc:
            raise HTTPException(status_code=504, detail="The Ollama request timed out.") from exc
        except httpx.HTTPStatusError as exc:
            raise HTTPException(status_code=502, detail=f"Ollama returned HTTP {exc.response.status_code}.") from exc

    raise HTTPException(status_code=500, detail="Unsupported AI_PROVIDER. Use 'ollama' or 'xai'.")


def parse_suggestions(raw: str, resume_text: str | None = None) -> list[dict]:
    """Parse suggestions and validate each target against the exact source resume field."""
    value = raw.strip()
    if value.startswith("```"):
        value = value.removeprefix("```json").removeprefix("```").strip()
        if value.endswith("```"):
            value = value[:-3].strip()
    try:
        payload = json.loads(value)
    except json.JSONDecodeError as exc:
        raise HTTPException(status_code=502, detail="AI returned suggestions in an invalid JSON format.") from exc

    items = payload.get("suggestions") if isinstance(payload, dict) else None
    if not isinstance(items, list):
        raise HTTPException(status_code=502, detail="AI response must contain a suggestions array.")

    resume_data = None
    if resume_text is not None:
        try:
            resume_data = json.loads(resume_text)
        except json.JSONDecodeError as exc:
            raise HTTPException(status_code=422, detail="Resume content must be valid JSON for tailoring.") from exc
        if not isinstance(resume_data, dict):
            raise HTTPException(status_code=422, detail="Resume content must be a JSON object.")

    allowed_roots = {"summary", "experience", "projects"}
    validated = []
    seen_targets = set()
    for item in items[:30]:
        if not isinstance(item, dict):
            continue
        target = str(item.get("targetPath", "")).strip()
        root = target.split(".", 1)[0]
        if root not in allowed_roots:
            continue
        if root in {"experience", "projects"} and not __import__("re").fullmatch(
            rf"{root}\.\d+\.description", target
        ):
            continue
        if root == "summary" and target != "summary":
            continue
        if target in seen_targets:
            continue
        suggested = str(item.get("suggestedText", "")).strip()
        # Preserve source whitespace for Java's exact source-text check.
        original = str(item.get("originalText", ""))
        if not suggested or len(suggested) > 5000:
            continue

        if resume_data is not None:
            if root == "summary":
                source_value = resume_data.get("summary", "")
            else:
                match = re.fullmatch(rf"{root}\.(\d+)\.description", target)
                index = int(match.group(1))
                entries = resume_data.get(root)
                if not isinstance(entries, list) or index >= len(entries) or not isinstance(entries[index], dict):
                    continue
                source_value = entries[index].get("description", "")
            source_value = source_value if isinstance(source_value, str) else str(source_value or "")
            if original != source_value:
                continue

        seen_targets.add(target)
        validated.append({
            "targetPath": target,
            "section": str(item.get("section", root))[:60],
            "originalText": original[:5000],
            "suggestedText": suggested,
            "rationale": str(item.get("rationale", ""))[:1500],
            "evidence": str(item.get("evidence", ""))[:1500],
        })
    return validated


@app.get("/health")
async def health():
    return {
        "status": "ok",
        "service": "careerai-ai",
        "provider": AI_PROVIDER,
        "model": active_model(),
        "configured": AI_PROVIDER != "xai" or bool(XAI_API_KEY),
    }


@app.post("/api/v1/ai/rewrite")
async def rewrite(req: RewriteRequest, x_internal_api_key: str | None = Header(default=None)):
    verify_internal_api_key(x_internal_api_key)
    prompt = (
        "You are a careful resume-writing assistant. Do not invent employers, dates, "
        "metrics, skills, degrees, or achievements. Preserve factual meaning. "
        f"Instruction: {req.instruction}\nText:\n{req.text}"
    )
    return {
        "rewrittenText": await generate_text(prompt),
        "model": active_model(),
        "provider": AI_PROVIDER,
    }


@app.post("/api/v1/ai/tailor-resume", response_model=TailorResumeResponse)
async def tailor_resume(req: TailorResumeRequest, x_internal_api_key: str | None = Header(default=None)):
    verify_internal_api_key(x_internal_api_key)
    prompt = (
        "You are an evidence-based resume tailoring assistant. Compare the supplied "
        "resume with the job description. Return ONLY valid JSON, with this exact shape: "
        '{"suggestions":[{"targetPath":"summary","section":"summary","originalText":"...","suggestedText":"...","rationale":"...","evidence":"..."}]}. '
        "Allowed targetPath values are summary, experience.N.description, and projects.N.description "
        "where N is a zero-based index that exists in the supplied resume. Create a suggestion "
        "only when there is a meaningful improvement grounded in the resume and job description. "
        "Never invent or imply skills, tools, employers, dates, qualifications, projects, "
        "responsibilities, metrics, or achievements. Do not add unsupported keywords. "
        "Keep the originalText faithful to the exact source field. If no safe improvement exists, "
        'return {"suggestions":[]}. The user must review every suggestion; do not claim the resume '
        "has been changed.\n\nRESUME JSON/TEXT:\n"
        f"{req.resumeText}\n\nJOB DESCRIPTION:\n{req.jobDescription}"
    )
    raw = await generate_text(prompt)
    return {
        "suggestions": parse_suggestions(raw, req.resumeText),
        "model": active_model(),
        "provider": AI_PROVIDER,
        "requiresUserReview": True,
    }


@app.post("/api/v1/documents/parse")
async def parse_document(
    file: UploadFile = File(...),
    x_internal_api_key: str | None = Header(default=None),
):
    verify_internal_api_key(x_internal_api_key)
    """Extract PDF/DOCX text locally; no third-party API is called."""
    try:
        data = await file.read(5 * 1024 * 1024 + 1)
        text = extract_text(file.filename or "document", data)
        return {
            "fileName": file.filename,
            "extractedText": text,
            "characters": len(text),
            "parser": "local",
        }
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
    except Exception as exc:
        raise HTTPException(
            status_code=422,
            detail="Could not parse document. It may be encrypted, damaged, or image-only.",
        ) from exc
    finally:
        await file.close()


@app.post("/api/v1/ats/analyze")
async def ats_analyze(req: AtsAnalyzeRequest, x_internal_api_key: str | None = Header(default=None)):
    verify_internal_api_key(x_internal_api_key)
    try:
        return analyze_resume(req.resumeText, req.jobDescription)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
