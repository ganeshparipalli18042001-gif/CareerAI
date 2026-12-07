# Phase 3 — ATS Analyzer

## Scope delivered
1. Resume-to-job-description analysis
2. Technical skill extraction from a curated skill dictionary
3. Matched/missing skills
4. Matched/missing job-description keywords
5. Heuristic match score with skill/keyword breakdown
6. Evidence-aware recommendations
7. Analysis history
8. Recommendation accept/reject state
9. JWT-protected Spring Boot endpoints
10. React UI

## Deliberate limitations
- This phase uses deterministic keyword/skill analysis; it does not claim to reproduce a proprietary ATS.
- It does not infer or fabricate years of experience, education, achievements or proficiency.
- It does not automatically modify a resume when a recommendation is accepted.
- Image-only/scanned PDFs need OCR and are not supported in this phase.
- Ollama is not required for ATS scoring; the existing rewrite feature continues to use Ollama.
