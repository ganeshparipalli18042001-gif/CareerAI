# Phase 3 — Privacy-First ATS Resume Analyzer

## Current architecture

React Resume Editor → authenticated Spring Boot API → FastAPI analysis engine.

Resume content is not saved in PostgreSQL. The browser holds the editable resume during the active session. Upload parsing returns extracted text to the browser, ATS analysis returns a one-time result, and PDF export returns a downloadable file. The account database remains limited to authentication/account data.

## Privacy behavior

- No create/list/update/delete resume API exists.
- Uploaded PDF/DOCX content is parsed in memory and is not written to disk or database by the application.
- Resume text is sent to the AI service only for the requested analysis.
- Job descriptions, ATS results, and recommendation decisions are not persisted.
- PDF export accepts the edited content in the request and returns the generated PDF.
- Signing out clears the in-browser editor state.
- Flyway migration `V5__remove_persisted_resume_and_ats_data.sql` drops the legacy resume, job description, analysis, and recommendation tables, including their existing rows.

This is application-level non-persistence. Hosting providers, reverse proxies, observability tools, or infrastructure logs must also be configured not to capture request bodies or uploaded files.

## Features

- Create and edit resume content in the browser.
- Import text-based PDF and DOCX files (5 MB maximum).
- Export the current resume directly to PDF without saving it.
- Compare current resume text with a job description.
- Show a heuristic match score, matched/missing skills and keywords, and recommendations.
- Keep analysis results in the current page session only.

Scanned/image-only PDFs need OCR, which is not included. Review extracted text before relying on it.

## Scoring limitations

The score is a deterministic heuristic, not a proprietary employer ATS score or a hiring prediction. The analyzer must not invent skills or qualifications. Recommendations are prompts for the user to verify, not automatic resume edits.

## Local configuration

- Backend: `http://localhost:8080`
- FastAPI: `http://localhost:8001`
- PostgreSQL: `jdbc:postgresql://localhost:5433/careerai`
- Override database settings with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.
- Override the AI service URL with `AI_SERVICE_URL`.

## Start services

Run services in separate PowerShell terminals from the repository root.

### FastAPI

```powershell
cd ai-service
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
python -m pytest -q
python -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8001
```

Health check: `http://127.0.0.1:8001/health`.

### Spring Boot

```powershell
cd backend
mvn --batch-mode verify
mvn spring-boot:run
```

Health check: `http://localhost:8080/actuator/health`.

### React

```powershell
cd frontend
npm install
npm run dev
```

Open the Vite URL printed in the terminal and sign in.

## API contracts

All endpoints require a Bearer JWT.

- `POST /api/v1/resumes/upload` — multipart field `file`; returns `fileName` and `extractedText` only.
- `POST /api/v1/resumes/export` — JSON body `{ "content": { ... } }`; returns a PDF attachment.
- `POST /api/v1/ats/analyze` — JSON body includes `resumeText`, `jobTitle`, optional `companyName`, and `jobDescription`; returns a one-time analysis result.

The FastAPI internal endpoint remains `POST /api/v1/ats/analyze`. Spring Boot calls it using the configured AI service URL; the browser does not call FastAPI directly.

## CI verification

GitHub Actions builds and tests the Java/Maven backend, builds the React frontend, and runs the Python test suite. CI success verifies automated checks; also verify upload, analysis, PDF download, and sign-out in a deployed browser environment.

## Troubleshooting

- FastAPI unavailable: confirm the service is running on port 8001 and check `AI_SERVICE_URL`.
- Database connection fails: verify PostgreSQL and `DB_URL`; PostgreSQL is used for account data, not resume content.
- Frontend returns 401: sign in again. Never share JWT tokens or commit secrets.
- No text extracted: confirm the PDF is text-based; OCR for scanned PDFs is not included.
