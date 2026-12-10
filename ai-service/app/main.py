import os
import httpx
from fastapi import FastAPI, HTTPException, UploadFile, File
from pydantic import BaseModel, Field
from .parser import extract_text
from .ats.analyzer import analyze_resume

app = FastAPI(title="CareerAI AI Service", version="0.3.0")

# Ollama remains the default for local development. Set AI_PROVIDER=xai in
# deployment and provide XAI_API_KEY through the hosting provider's secrets.
AI_PROVIDER = os.getenv("AI_PROVIDER", "ollama").strip().lower()
OLLAMA_URL = os.getenv("OLLAMA_URL", "http://localhost:11434").rstrip("/")
OLLAMA_MODEL = os.getenv("OLLAMA_MODEL", "llama3.2")
XAI_BASE_URL = os.getenv("XAI_BASE_URL", "https://api.x.ai/v1").rstrip("/")
XAI_API_KEY = os.getenv("XAI_API_KEY")
XAI_MODEL = os.getenv("XAI_MODEL", "grok-4.7")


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


def active_model() -> str:
    return XAI_MODEL if AI_PROVIDER == "xai" else OLLAMA_MODEL


def extract_xai_output(data: dict) -> str:
    """Extract visible text from the xAI Responses API response."""
    direct_text = data.get("output_text")
    if isinstance(direct_text, str) and direct_text.strip():
        return direct_text.strip()

    parts = []
    for item in data.get("output", []):
        if item.get("type") != "message":
            continue
        for content in item.get("content", []):
            if content.get("type") in ("output_text", "text"):
                text = content.get("text")
                if isinstance(text, str) and text.strip():
                    parts.append(text.strip())

    return "\n".join(parts).strip()


async def generate_text(prompt: str) -> str:
    """Generate text with the configured provider (xAI or local Ollama)."""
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
                    json={
                        "model": XAI_MODEL,
                        "input": prompt,
                        "store": False,
                    },
                )
                response.raise_for_status()
                result = extract_xai_output(response.json())
                if not result:
                    raise HTTPException(
                        status_code=502,
                        detail="xAI returned an empty response.",
                    )
                return result
        except httpx.ConnectError as exc:
            raise HTTPException(
                status_code=503,
                detail="Could not connect to the xAI API.",
            ) from exc
        except httpx.TimeoutException as exc:
            raise HTTPException(
                status_code=504,
                detail="The xAI request timed out.",
            ) from exc
        except httpx.HTTPStatusError as exc:
            # Do not return provider response bodies because they may contain
            # request metadata. The API key is never included in error details.
            raise HTTPException(
                status_code=502,
                detail=f"xAI returned HTTP {exc.response.status_code}.",
            ) from exc

    if AI_PROVIDER == "ollama":
        try:
            async with httpx.AsyncClient(timeout=90) as client:
                response = await client.post(
                    f"{OLLAMA_URL}/api/generate",
                    json={
                        "model": OLLAMA_MODEL,
                        "prompt": prompt,
                        "stream": False,
                    },
                )
                response.raise_for_status()
                return response.json().get("response", "").strip()
        except httpx.ConnectError as exc:
            raise HTTPException(
                status_code=503,
                detail="Ollama is not running or OLLAMA_URL is unreachable.",
            ) from exc
        except httpx.TimeoutException as exc:
            raise HTTPException(
                status_code=504,
                detail="The Ollama request timed out.",
            ) from exc
        except httpx.HTTPStatusError as exc:
            raise HTTPException(
                status_code=502,
                detail=f"Ollama returned HTTP {exc.response.status_code}.",
            ) from exc

    raise HTTPException(
        status_code=500,
        detail="Unsupported AI_PROVIDER. Use 'ollama' or 'xai'.",
    )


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
async def rewrite(req: RewriteRequest):
    prompt = (
        "You are a careful resume-writing assistant. Do not invent employers, dates, "
        "metrics, skills, degrees, or achievements. Preserve factual meaning. "
        f"Instruction: {req.instruction}\nText:\n{req.text}"
    )
    rewritten = await generate_text(prompt)
    return {
        "rewrittenText": rewritten,
        "model": active_model(),
        "provider": AI_PROVIDER,
    }


@app.post("/api/v1/ai/tailor-resume")
async def tailor_resume(req: TailorResumeRequest):
    prompt = (
        "You are an evidence-based resume tailoring assistant. Compare the resume "
        "with the job description and produce specific, truthful improvements. "
        "Never invent or imply skills, tools, employers, dates, qualifications, "
        "projects, responsibilities, metrics, or achievements that are not supported "
        "by the supplied resume. Do not keyword-stuff. Clearly separate: "
        "1) suggested professional summary, 2) suggested experience bullet rewrites, "
        "3) relevant project bullet rewrites, 4) important job-description keywords "
        "already supported by the resume, and 5) skill gaps that the candidate should "
        "not claim unless they are true. Mark every proposed change as a suggestion "
        "for user review; do not claim that the resume has been modified.\n\n"
        f"RESUME:\n{req.resumeText}\n\n"
        f"JOB DESCRIPTION:\n{req.jobDescription}"
    )
    suggestions = await generate_text(prompt)
    return {
        "suggestions": suggestions,
        "model": active_model(),
        "provider": AI_PROVIDER,
        "requiresUserReview": True,
    }


@app.post("/api/v1/documents/parse")
async def parse_document(file: UploadFile = File(...)):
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
async def ats_analyze(req: AtsAnalyzeRequest):
    try:
        return analyze_resume(req.resumeText, req.jobDescription)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
