# CareerAI Phase 2 — Resume Builder

## Scope

- Create a resume from scratch using structured sections.
- Import an existing PDF or DOCX and extract text locally.
- Save, list, edit, delete and export resumes.
- All resume records are scoped to the authenticated user.
- No external AI API is used for document parsing.

## Project additions

```text
backend/src/main/java/com/careerai/resume/
  Resume.java
  ResumeRepository.java
  ResumeDtos.java
  ResumeService.java
  ResumeController.java
backend/src/main/resources/db/migration/
  V2__resume_builder.sql
backend/src/test/java/com/careerai/resume/
  ResumeServiceTest.java
ai-service/app/parser.py
ai-service/tests/test_parser.py
frontend/src/App.jsx
```

## Database migration

Flyway runs `V2__resume_builder.sql` after V1 when the Spring Boot application starts. The `resumes` table stores the structured resume JSON as text, its owner, title, original filename and timestamps. The JSON approach keeps Phase 2 flexible while the schema is evolving. A later migration can normalize sections after product requirements stabilize.

## API contracts

All routes require `Authorization: Bearer <JWT>`.

| Method | Path | Body / result |
|---|---|---|
| GET | `/api/v1/resumes` | Current user's resume list |
| POST | `/api/v1/resumes` | `{ "title": "Backend Resume", "content": { ... } }` |
| GET | `/api/v1/resumes/{id}` | One owned resume |
| PUT | `/api/v1/resumes/{id}` | Same shape as create |
| DELETE | `/api/v1/resumes/{id}` | 204 |
| POST | `/api/v1/resumes/upload` | Multipart field `file`; PDF/DOCX, max 5 MB |
| POST | `/api/v1/resumes/{id}/export` | PDF attachment |

Example content:

```json
{
  "fullName": "Ganesh Paripalli",
  "email": "ganesh@example.com",
  "phone": "9876543210",
  "location": "Hyderabad, India",
  "summary": "Java backend developer...",
  "skills": ["Java", "Spring Boot", "PostgreSQL"],
  "experience": [{"role":"Software Engineer","company":"Example","startDate":"2024","endDate":"Present","description":"Built REST APIs"}],
  "education": [{"degree":"B.Tech CSE","institution":"Example College","year":"2024"}],
  "projects": [{"name":"CareerAI","description":"Resume builder"}]
}
```

## Local parsing service

The FastAPI service exposes `POST /api/v1/documents/parse` with multipart field `file`. It uses `pypdf` for PDF and `python-docx` for DOCX. It does not call an LLM. This service can be used by a later parsing workflow; the current Spring Boot upload endpoint also parses locally using Apache Tika so the UI works without needing a second service running.

Limitations: scanned/image-only PDFs need OCR, which is intentionally not included in this phase. Parser extraction is a starting point, not a guaranteed perfect reconstruction. Review and correct every field before saving or exporting.

## Windows 11 setup

Install Java 21, Maven 3.9+, Node.js 22 LTS, Python 3.12, PostgreSQL 16, Git and Postman.

1. Start PostgreSQL and create database `careerai`.
2. In PowerShell, set environment variables for the current terminal:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/careerai"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="YOUR_POSTGRES_PASSWORD"
$env:JWT_SECRET="replace-with-a-random-secret-at-least-32-characters"
```

3. Start Java backend (Flyway applies V1 and V2 automatically):

```powershell
cd backend
mvn spring-boot:run
```

4. Start Python parser service in another PowerShell window:

```powershell
cd ai-service
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

5. Start React frontend in another PowerShell window:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api` to Spring Boot on port 8080.

## Tests

Backend:

```powershell
cd backend
mvn test
```

Frontend production build:

```powershell
cd frontend
npm run build
```

Python parser:

```powershell
cd ai-service
.\.venv\Scripts\Activate.ps1
python -m pytest -q
```

## Security / production hardening still required

- Store uploaded originals in private object storage with retention and malware scanning; Phase 2 currently parses in-memory and stores extracted content, not the uploaded original.
- PDF export now renders the structured resume sections (contact details, summary, skills, experience, education and projects) and continues onto additional A4 pages when needed. It is a clean baseline layout; branded templates and advanced typography are later enhancements.
- Use HttpOnly secure cookies or another hardened token strategy rather than localStorage for production.
- Add rate limits, audit logs, request-size limits at the reverse proxy, encrypted backups, account deletion and privacy/retention controls.
- Validate file content, extension and size. Never trust the client filename or expose local file paths.
