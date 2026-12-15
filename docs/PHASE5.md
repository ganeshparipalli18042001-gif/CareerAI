# Phase 5 — Resume-driven Job Discovery

## What it does
- Uses the authenticated user's saved primary resume; no second upload or manual role entry is required.
- Detects supported technical skills from the extracted resume text.
- Classifies the detected stack into Backend, Frontend and Full Stack areas.
- Searches multiple title patterns per area, including generic Software Engineer, Software Developer and SDE titles.
- Ranks returned listings using skill overlap in the job title and description, role-area evidence and an experience-fit adjustment.
- Deduplicates listings and provides the original provider apply link.
- A job's "Tailor my resume" action passes its description into the existing Phase 4 tailoring workflow. The saved primary resume is never modified.

## India listings provider
The first provider adapter uses the Adzuna India search endpoint. Adzuna requires an app ID and app key from https://developer.adzuna.com/.

Set these backend environment variables in Render (not Vercel):
- `ADZUNA_APP_ID`
- `ADZUNA_APP_KEY`

Never put provider credentials in frontend code or commit them to Git. If credentials are not configured, the API returns the detected profile and a clear setup message rather than fabricated jobs.

## API
Authenticated endpoint:

`GET /api/v1/jobs/recommendations?track=ALL&location=India`

Supported `track` values:
- `ALL`
- `BACKEND`
- `FRONTEND`
- `FULL_STACK`

The API reads the primary resume belonging to the JWT-authenticated user. It does not accept arbitrary user IDs or resume text from the browser.

## Matching notes and limitations
- Generic job titles are included when the description matches the resume's technologies; title alone is not enough.
- Experience extraction and job-description requirement matching are heuristic estimates. They should be shown as guidance, not a guarantee of eligibility.
- The initial skill dictionary is intentionally technology-agnostic but finite. Expand it with tests as additional stacks are supported.
- Adzuna's available listings, coverage, rate limits and terms depend on the provider account. This adapter is not a crawler for LinkedIn or Naukri and does not claim to return every job on the internet.
- A missing salary or experience requirement is left unknown; it is not inferred.
