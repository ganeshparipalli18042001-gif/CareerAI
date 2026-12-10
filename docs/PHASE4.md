# Phase 4 — AI Resume Tailoring

Phase 4 adds evidence-based resume tailoring while preserving the original resume and the Phase 3 ATS Analyzer.

## Architecture

- React: `frontend/src/ResumeTailoring.jsx`
- Spring Boot: `com.careerai.tailoring`
- Python FastAPI: `POST /api/v1/ai/tailor-resume`
- AI providers: xAI Grok for configured deployments; Ollama for local development
- Persistence: Flyway migration `V5__resume_tailoring.sql`

The browser calls Spring Boot only. The xAI API key stays in the FastAPI environment and is never sent to React.

## Configure the AI service

Local Ollama remains the default:

```powershell
$env:AI_PROVIDER = "ollama"
$env:OLLAMA_URL = "http://localhost:11434"
$env:OLLAMA_MODEL = "llama3.2"
```

To use xAI Grok, set a newly generated API key in the FastAPI process environment:

```powershell
$env:AI_PROVIDER = "xai"
$env:XAI_API_KEY = Read-Host "Enter xAI API key"
$env:XAI_MODEL = "grok-4.7"
$env:XAI_BASE_URL = "https://api.x.ai/v1"
```

Do not put API keys in source files, frontend environment variables, screenshots, or Git commits. Configure production secrets in the hosting platform's secret manager. The xAI API is usage-billed; configure account spending controls before enabling public access.

## Spring Boot configuration

```powershell
$env:AI_SERVICE_URL = "http://localhost:8001"
```

### Unicode PDF font

The PDF exporter supports an optional Unicode TrueType font. Set `PDF_FONT_PATH` to a local TTF file such as Google's Noto Sans Telugu when resumes contain Telugu or other scripts covered by that font:

```powershell
$env:PDF_FONT_PATH = "D:\\Fonts\\NotoSansTelugu-Regular.ttf"
```

The font is embedded in the generated PDF. If no font path is configured, the exporter uses standard Helvetica and is suitable only for text supported by that font. Choose a font that covers the scripts present in your users' resumes.

Flyway applies V5 automatically when the backend starts with the configured database. Do not edit previously applied migrations or delete Flyway history.

## API contract

All endpoints below require the existing CareerAI JWT.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/tailoring/sessions` | Generate suggestions for a saved resume and job description |
| GET | `/api/v1/tailoring/sessions` | List the current user's tailoring sessions |
| GET | `/api/v1/tailoring/sessions/{sessionId}` | Read a session and its suggestions |
| PATCH | `/api/v1/tailoring/sessions/{sessionId}/suggestions/{suggestionId}` | Set suggestion status to PENDING, ACCEPTED or REJECTED |
| POST | `/api/v1/tailoring/sessions/{sessionId}/apply` | Create a new resume from accepted suggestions |

Create-session request:

```json
{
  "resumeId": "saved-resume-uuid",
  "jobTitle": "Java Backend Developer",
  "jobDescription": "At least 80 characters of job description..."
}
```

Apply request has no body. The response contains the newly created resume, which can be exported through the existing `POST /api/v1/resumes/{id}/export` endpoint.

## Review and version rules

1. AI suggestions are stored as PENDING and do not modify the original resume.
2. A user explicitly accepts or rejects each suggestion.
3. Only accepted suggestions are applied.
4. Supported target paths are `summary`, `experience.N.description`, and `projects.N.description`.
5. The backend checks that the source field still matches the text used to generate the suggestion. If the source changed, it rejects the apply request rather than overwriting newer edits.
6. Applying creates a new resume row linked to its original through `parent_resume_id`.
7. The original resume remains unchanged and available for export.

The AI prompt instructs the model not to invent skills, employers, dates, qualifications, responsibilities, projects, metrics, or achievements. Suggestions still require human verification.

## Manual smoke test

1. Start PostgreSQL and the backend. Confirm Flyway applies V5.
2. Start Ollama or configure a valid xAI API key for FastAPI.
3. Start FastAPI on port 8001 and React on port 5173.
4. Sign in and upload or select a saved resume.
5. Paste a relevant job description and generate suggestions.
6. Accept one suggestion and reject another.
7. Apply accepted suggestions.
8. Confirm a new resume appears in the resume list and the original remains unchanged.
9. Export the tailored resume as PDF.
10. Run the existing ATS Analyzer to confirm Phase 3 remains available.

## Tests

The AI service tests include structured suggestion parsing, allowed target validation, duplicate target handling, and invalid JSON handling. GitHub Actions runs the existing backend, frontend, and AI-service CI jobs on feature branches.
