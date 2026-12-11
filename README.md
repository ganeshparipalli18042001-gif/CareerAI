# CareerAI — Phase 1 Foundation

Public-user AI ATS + Resume Builder for India. Initial target: Java Backend / Spring Boot / Microservices, 2–3 years.
This is a runnable Phase 1 foundation: registration/login, profile, dashboard shell, PostgreSQL schema, and an AI-service health endpoint.

## Stack
- React + Vite
- Java 21 + Spring Boot 3.4 + Spring Security + JWT
- PostgreSQL 16
- Python 3.12 + FastAPI (AI service scaffold; Ollama optional)

## Requirements
Java 21, Maven 3.9+, Node 22+, Python 3.12+, PostgreSQL 16.

## 1. Database
Create a PostgreSQL database named `careerai`, then set environment variables:
`DB_URL=jdbc:postgresql://localhost:5432/careerai`, `DB_USERNAME=postgres`, `DB_PASSWORD=postgres`,
`JWT_SECRET` to a random secret of at least 32 characters.

Flyway creates the tables automatically.

## 2. Run backend
```bash
cd backend
export DB_URL=jdbc:postgresql://localhost:5432/careerai
export DB_USERNAME=postgres
export DB_PASSWORD=postgres
export JWT_SECRET='replace-this-with-a-long-random-secret-at-least-32-chars'
mvn spring-boot:run
```
API: http://localhost:8080
Health: http://localhost:8080/actuator/health

## 3. Run AI service
```bash
cd ai-service
python -m venv .venv
source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
uvicorn app.main:app --reload --host 127.0.0.1 --port 8001
```
AI health: http://localhost:8001/health
Optional local model: install Ollama and pull a model, then set `OLLAMA_URL=http://localhost:11434`, `OLLAMA_MODEL=llama3.2`.

## 4. Run frontend
```bash
cd frontend
npm install
npm run dev
```
Open http://localhost:5173. Vite proxies `/api` to Spring Boot.

## API contracts — Phase 1
- `POST /api/v1/auth/register` JSON `{ "fullName":"...", "email":"...", "password":"..." }`
- `POST /api/v1/auth/login` JSON `{ "email":"...", "password":"..." }`
- `GET /api/v1/users/me` Authorization: `Bearer <token>`
- `GET /api/v1/profile` Authorization: `Bearer <token>`
- `PUT /api/v1/profile` JSON `{ "phone":"", "city":"", "targetRole":"Java Backend Developer", "experienceYears":2, "skills":["Java","Spring Boot"] }`

All auth responses return `{ "token":"...", "tokenType":"Bearer", "user":{...} }`.

## Roadmap
1. Foundation (this ZIP): auth, profile, database, app shell.
2. Resume: PDF/DOCX upload, parsing, structured resume editor and PDF export.
3. ATS: job-description parsing, transparent rule-based score, missing keywords, suggestions.
4. Jobs: India-focused job search provider adapters, filters, match ranking, saved jobs.
5. Applications: tracker, interview calendar, analytics.
6. AI: local Ollama integration for rewrite and explanations; deterministic fallbacks.

## Production notes
- Never expose DB credentials or JWT secret in frontend.
- Use HTTPS, rate limiting, email verification, password reset, privacy/retention controls, malware scanning for uploads, and audit logging before public launch.
- Free hosting tiers have sleep, storage, bandwidth and compute limits. A local Ollama model is free to run on your own computer, but a public cloud app cannot use your local model unless you expose a secured inference server. Do not promise unlimited free AI inference.

## Phase 2 — Resume Builder

Phase 2 adds create-from-scratch and upload-and-edit workflows. Authenticated users can create, list, edit, delete and export resumes. PDF/DOCX upload is capped at 5 MB and parsed locally by Apache Tika in the Spring Boot API. The Python FastAPI service also exposes a local parser endpoint using `pypdf` and `python-docx`.

See [`docs/PHASE2.md`](docs/PHASE2.md) for Windows 11 setup, migration details, API contracts, test commands and known limitations.

### Phase 2 API endpoints

- `GET /api/v1/resumes`
- `POST /api/v1/resumes`
- `GET /api/v1/resumes/{id}`
- `PUT /api/v1/resumes/{id}`
- `DELETE /api/v1/resumes/{id}`
- `POST /api/v1/resumes/upload` (multipart `file`, PDF/DOCX, max 5 MB)
- `POST /api/v1/resumes/{id}/export` (PDF)
