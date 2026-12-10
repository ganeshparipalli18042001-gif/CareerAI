# CareerAI staging deployment

This staging setup keeps the existing `main` branch untouched. The deployment configuration is defined in `render.yaml`; the React frontend is deployed separately to Vercel.

## Architecture

- **Frontend:** Vercel, project root `frontend`, Vite build output `dist`.
- **Backend:** Render Docker web service, Spring Boot / Java 21.
- **AI service:** Render Docker web service, FastAPI / Python 3.12.
- **Database:** Render PostgreSQL 16.
- **AI provider:** xAI (Grok). The API key is entered as a Render secret and is never stored in Git.

The AI service is publicly routable on Render, so its rewrite and tailoring endpoints require the generated `AI_SERVICE_API_KEY`. The backend receives that same secret through a Render service reference and sends it server-to-server. Do not expose this key as a `VITE_*` variable.

## 1. Create the Vercel frontend first

1. In Vercel, choose **Add New > Project** and import the same GitHub repository.
2. Set **Root Directory** to `frontend`.
3. Framework preset: **Vite**. Build command: `npm run build`. Output directory: `dist`.
4. You can deploy once with the default API path to establish the Vercel project URL; the app's API calls will not work until the backend is deployed.
5. Copy the Vercel deployment origin, e.g. `https://your-project.vercel.app`.

## 2. Create Render resources

1. Sign in to Render and choose **New > Blueprint**.
2. Connect `ganeshparipalli18042001-gif/CareerAI`.
3. Select branch `deploy/staging-render-vercel`.
4. Render reads the root `render.yaml` and previews the PostgreSQL database, AI service, and backend service.
5. Review the resources and apply the Blueprint.
6. When prompted, enter a **newly rotated xAI API key** for `XAI_API_KEY` and the exact Vercel origin for `CORS_ALLOWED_ORIGINS`. Do not reuse any key that may have been exposed previously.
7. Wait for the AI service and backend health checks to pass. Copy the public backend URL, for example `https://careerai-api.onrender.com`.

The Blueprint currently uses free plans for an initial staging smoke test. Render free web services spin down after 15 minutes without traffic and can take about a minute to wake. Free PostgreSQL has a 1 GB limit and expires 30 days after creation; it has no backups. These resources are for temporary testing, not persistent or production data. Review current Render limits before applying. <Cite refs="turn581714search0;turn581714search1"/>

## 3. Connect the frontend to the API

1. In Vercel, open the project **Settings > Environment Variables**.
2. Add `VITE_API_BASE_URL` with the deployed Render API URL plus `/api/v1`, e.g. `https://careerai-api.onrender.com/api/v1`.
3. Redeploy the frontend so the build includes this public API base URL.
4. If the Vercel domain changes, update `CORS_ALLOWED_ORIGINS` on the Render API to the exact Vercel origin (scheme and hostname only; no trailing slash). For multiple trusted origins, separate them with commas. Save and redeploy the backend.

## 4. Staging smoke test

1. Open the Vercel URL and register a staging-only account.
2. Upload a small PDF or DOCX, review extracted content, and save the resume.
3. Run ATS analysis against a real job description.
4. Generate tailoring suggestions. Confirm the session records provider/model and suggestions.
5. Accept one suggestion and reject another; confirm the original resume has not changed.
6. Apply accepted suggestions; confirm a new resume version appears.
7. Export the new version to PDF and open it.
8. Sign out and sign in again; verify resume and analysis history persist.

## 5. Operational safety

- Use staging-only test accounts and non-sensitive sample resumes until privacy, retention, and access controls have been reviewed.
- Never commit API keys, JWT secrets, database credentials, or the internal AI service key.
- Rotate any credential that has been exposed. Keep xAI credentials only in Render's secret environment variables.
- Do not merge this branch into `main` until staging checks are complete.
- Free instances may sleep; the first request after inactivity can take longer.
