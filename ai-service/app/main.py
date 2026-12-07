import os
import httpx
from fastapi import FastAPI, HTTPException, UploadFile, File
from pydantic import BaseModel, Field
from .parser import extract_text
from .ats.analyzer import analyze_resume

app = FastAPI(title="CareerAI Local AI Service", version="0.2.0")
OLLAMA_URL = os.getenv("OLLAMA_URL", "http://localhost:11434")
OLLAMA_MODEL = os.getenv("OLLAMA_MODEL", "llama3.2")

class RewriteRequest(BaseModel):
    text: str = Field(min_length=10, max_length=6000)
    instruction: str = Field(default="Rewrite professionally for a Java backend resume.", max_length=500)

class AtsAnalyzeRequest(BaseModel):
    resumeText: str = Field(min_length=30, max_length=30000)
    jobDescription: str = Field(min_length=80, max_length=20000)

@app.get("/health")
async def health():
    return {"status": "ok", "service": "careerai-ai", "model": OLLAMA_MODEL}

@app.post("/api/v1/ai/rewrite")
async def rewrite(req: RewriteRequest):
    prompt = (
        "You are a careful resume-writing assistant. Do not invent employers, dates, "
        "metrics, skills, degrees, or achievements. Preserve factual meaning. "
        f"Instruction: {req.instruction}\nText:\n{req.text}"
    )
    try:
        async with httpx.AsyncClient(timeout=90) as client:
            response = await client.post(
                f"{OLLAMA_URL}/api/generate",
                json={"model": OLLAMA_MODEL, "prompt": prompt, "stream": False},
            )
            response.raise_for_status()
            data = response.json()
            return {"rewrittenText": data.get("response", "").strip(), "model": OLLAMA_MODEL, "provider": "ollama"}
    except httpx.ConnectError:
        raise HTTPException(status_code=503, detail="Ollama is not running. Start Ollama locally or configure OLLAMA_URL.")
    except httpx.HTTPStatusError as exc:
        raise HTTPException(status_code=502, detail=f"Ollama returned HTTP {exc.response.status_code}")

@app.post("/api/v1/documents/parse")
async def parse_document(file: UploadFile = File(...)):
    """Extract PDF/DOCX text locally; no third-party API is called."""
    try:
        data = await file.read(5 * 1024 * 1024 + 1)
        text = extract_text(file.filename or "document", data)
        return {"fileName": file.filename, "extractedText": text, "characters": len(text), "parser": "local"}
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
    except Exception as exc:
        raise HTTPException(status_code=422, detail="Could not parse document. It may be encrypted, damaged, or image-only.") from exc
    finally:
        await file.close()

@app.post("/api/v1/ats/analyze")
async def ats_analyze(req: AtsAnalyzeRequest):
    try:
        return analyze_resume(req.resumeText, req.jobDescription)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
