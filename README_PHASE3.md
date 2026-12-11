# Phase 3 — ATS Resume Analyzer

## Current implementation

Phase 3 is integrated in the repository. No ZIP extraction, manual source copying, or extra React import is required.

**Flow:** React ATS Analyzer → authenticated Spring Boot API → FastAPI analysis engine → PostgreSQL persistence.

The browser communicates only with Spring Boot. FastAPI's ATS route is an internal service endpoint and should not be exposed directly to the browser.

## Features

- Select a saved resume and compare it with a job description.
- Detect recognized technical skills and job-description keywords.
- Show matched/missing skills, matched/missing keywords, and a transparent match score.
- Generate evidence-linked improvement recommendations.
- Persist analysis history and recommendation decisions.
- Enforce JWT authentication and per-user resume/analysis ownership in Spring Boot.

## Scoring limitations

The score is a deterministic heuristic, not a proprietary employer ATS score or a hiring prediction. When recognized skills are present in the job description, scoring weights skill coverage at 70% and selected keyword coverage at 30%. If no recognized skills are detected, keyword coverage is used. The analyzer must not invent skills or qualifications; recommendations are prompts for the user to verify, not automatic resume edits.

## Local configuration

The committed Spring Boot configuration uses these defaults:

- Backend: `http://localhost:8080`
- FastAPI: `http://localhost:8001`
- PostgreSQL: `jdbc:postgresql://localhost:5433/careerai`
- Database username/password defaults: `postgres` / `postgres`

Override database settings with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. Override the AI service URL with `AI_SERVICE_URL`. Use your actual local PostgreSQL port; do not assume 5432.

Flyway migration `V4__ats_analysis.sql` creates the job description, analysis, and recommendation tables. Let Flyway apply it on backend startup. Do not edit an already-applied migration; create a new forward migration for future schema changes.

## Start the services

Run these in separate PowerShell terminals from `D:\\Softwares\\CareerAi\\CareerAI`.

### 1. FastAPI

```powershell
cd ai-service
.\\.venv\\Scripts\\Activate.ps1
python -m pip install -r requirements.txt
python -m pytest -q
python -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8001
```

Health check: `http://127.0.0.1:8001/health`

ATS analysis does not require Ollama. The existing rewrite endpoint still uses Ollama.

### 2. Spring Boot

```powershell
cd backend
mvn --batch-mode verify
mvn spring-boot:run
```

Health check: `http://localhost:8080/actuator/health`

### 3. React

```powershell
cd frontend
npm install
npm run dev
```

Open the Vite URL printed in the terminal and sign in.

## End-to-end acceptance checklist

1. Register or sign in.
2. Create a resume or upload a text-based PDF/DOCX and save it.
3. Confirm the saved resume appears in ATS Analyzer.
4. Enter a job title and a job description of at least 80 characters.
5. Run analysis and verify the score, breakdown, skill/keyword matches, and recommendations.
6. Accept or reject a recommendation.
7. Refresh the page, reopen the analysis, and confirm history and recommendation status persist.
8. Confirm one account cannot access another account's resume or analysis.

Scanned/image-only PDFs need OCR, which is outside Phase 3. Uploaded text is extracted locally; review the parsed content before relying on it.

## Spring Boot API

All routes below require a Bearer JWT:

- `POST /api/v1/ats/analyze`
- `GET /api/v1/ats/analyses`
- `GET /api/v1/ats/analyses/{analysisId}`
- `PATCH /api/v1/ats/analyses/{analysisId}/recommendations/{recommendationId}`

The FastAPI internal endpoint is `POST /api/v1/ats/analyze`; Spring Boot calls it at the configured AI service URL.

## CI verification

GitHub Actions verifies the Java/Maven backend, builds the React frontend, and runs the Python test suite. CI success verifies those automated checks, but it does not replace the browser-to-database acceptance checklist above.

## Troubleshooting

- FastAPI health check fails: confirm the service is running on port 8001.
- Spring Boot reports AI service unavailable: check `AI_SERVICE_URL` or `app.ai-service.url`.
- Database connection fails: verify PostgreSQL is running and `DB_URL` uses the actual port/database.
- Flyway fails: inspect the first migration error; do not rerun or modify an applied migration manually.
- Resume is missing from ATS Analyzer: save it in Resume Builder first.
- No text was extracted: confirm the PDF is text-based; OCR for scanned PDFs is not included.
- Frontend returns 401: sign in again. Never share JWT tokens or commit secrets.
