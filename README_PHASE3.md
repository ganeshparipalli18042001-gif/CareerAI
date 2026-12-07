# CareerAI Phase 3 — ATS Analyzer

This is an additive Phase 3 package for the existing CareerAI project. It adds:
- Job description submission and persistence
- Deterministic resume/JD skill and keyword matching
- Explainable ATS-style match score (heuristic, not a promise of an employer ATS score)
- Matched and missing skills/keywords
- Evidence-aware recommendations
- Analysis history
- Accept/reject status for recommendations
- React ATS Analyzer screen

## Architecture

React -> Spring Boot (JWT authentication, ownership checks, persistence) -> FastAPI ATS engine -> PostgreSQL.

The browser must call Spring Boot only. Do not expose FastAPI directly to the browser or add a public route to port 8001.

## Important compatibility notes

- The package targets the existing package root `com.careerai`.
- It expects the existing `Resume` entity and `ResumeRepository` under `com.careerai.resume`.
- It expects the existing JWT filter to authenticate `/api/v1/**` routes.
- It adds Flyway migration V4. Your local project already has V1, V2 and V3, so do not replace them.
- The existing resume upload stores extracted text under `content.rawText`. The analyzer uses it when present and otherwise builds analysis text from the resume JSON fields.
- No existing Phase 1/2 files are overwritten by this package. `AtsAnalyzer.jsx` and `ats.css` are new files. `main.py` is supplied as a merged replacement retaining the existing `/health`, `/api/v1/ai/rewrite`, and `/api/v1/documents/parse` endpoints.

## Installation order

1. Back up the current project or commit your current work locally.
2. Extract this ZIP.
3. Copy the contents of `CareerAI_Phase3/` into your project root `D:\Softwares\CareerAi\CareerAI`, preserving folders.
4. Replace `ai-service\app\main.py` with the supplied `ai-service\app\main.py`.
5. Copy the new ATS Python package and tests.
6. Copy the Java source files into the matching `backend\src\main\java\com\careerai\...` folders.
7. Copy `V4__ats_analysis.sql` into `backend\src\main\resources\db\migration\`.
8. Add the AI service URL property shown below to `application.yml`.
9. Integrate the React component using the small instructions below.
10. Start FastAPI, then Spring Boot, then Vite. Follow the smoke-test steps.

### application.yml addition

Add under the existing `app:` section (keep your existing `jwt` settings):

```yaml
  ai-service:
    url: ${AI_SERVICE_URL:http://localhost:8001}
```

Indentation matters. It should be a sibling of `jwt`, not nested inside `jwt`.

### React integration

In `frontend/src/App.jsx`:

1. Add this import with the other imports:

```jsx
import AtsAnalyzer from './AtsAnalyzer';
```

2. In the authenticated dashboard JSX, locate the end of the resume builder grid:

```jsx
</div>{message&&<p className="notice">{message}</p>}
```

Change it to:

```jsx
</div><AtsAnalyzer />{message&&<p className="notice">{message}</p>}
```

If your App.jsx markup has changed, place `<AtsAnalyzer />` after the resume builder section and before the dashboard's closing section. Do not place it in the login/register branch.

## Run

### Terminal 1 — Python AI service

```powershell
cd D:\Softwares\CareerAi\CareerAI\ai-service
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
python -m pytest tests -v
python -m uvicorn app.main:app --reload --host 127.0.0.1 --port 8001
```

The ATS analyzer does not require Ollama. The existing rewrite endpoint still uses Ollama.

### Terminal 2 — Spring Boot

```powershell
cd D:\Softwares\CareerAi\CareerAI\backend
mvn clean test
mvn spring-boot:run
```

Flyway should apply V4 automatically. Do not manually execute the SQL if Flyway is enabled.

### Terminal 3 — React

```powershell
cd D:\Softwares\CareerAi\CareerAI\frontend
npm run dev
```

Open the Vite URL shown in the terminal and sign in.

## Smoke test

1. Upload or create a resume and save it.
2. Scroll to **ATS Analyzer**.
3. Select the saved resume.
4. Enter a job title and paste a complete job description.
5. Click **Analyze resume**.
6. Verify the score, matched skills, missing skills, matched keywords, missing keywords and recommendations.
7. Accept or reject one recommendation.
8. Refresh the page and verify the recommendation status and analysis history persist.

## API endpoints

All endpoints below require the existing Bearer JWT.

- `POST /api/v1/ats/analyze`
- `GET /api/v1/ats/analyses`
- `GET /api/v1/ats/analyses/{analysisId}`
- `PATCH /api/v1/ats/analyses/{analysisId}/recommendations/{recommendationId}`

The FastAPI internal endpoint is `POST /api/v1/ats/analyze`; it is intended for Spring Boot-to-FastAPI communication.

## Scoring interpretation

The Python service uses a transparent deterministic heuristic:
- 70% skill coverage against skills detected in the job description
- 30% keyword coverage against selected meaningful job-description terms

If no recognized technical skills are found in the job description, the score uses keyword coverage only. This is a comparison aid, not a real employer ATS score or a guarantee of selection. Missing skills are not added to the resume. A recommendation must be accepted only when it accurately reflects the candidate's real experience.

## Troubleshooting

- FastAPI `503`: ensure port 8001 is running.
- Spring Boot `503 AI service unavailable`: verify `app.ai-service.url` and FastAPI health at `http://localhost:8001/health`.
- Flyway migration error: stop Spring Boot, inspect the error, and do not edit an already-applied migration. Fix forward with a new migration.
- Resume not listed: save it in the existing Resume Builder first.
- No extracted resume text: open the resume in the editor and ensure it contains text; scanned image-only PDFs need OCR, which is not part of this phase.
- Frontend 401: sign in again; do not paste JWT tokens into chat or source files.
