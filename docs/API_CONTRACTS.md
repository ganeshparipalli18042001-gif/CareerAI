# API Contracts

Base URL: `/api/v1`

## Authentication
### POST `/auth/register`
Request: `{ "fullName": "A User", "email": "user@example.com", "password": "at-least-8-chars" }`
201: `{ "token": "...", "tokenType": "Bearer", "user": { "id": "...", "fullName": "...", "email": "..." } }`
409 duplicate email; 400 validation error.

### POST `/auth/login`
Request: `{ "email": "user@example.com", "password": "..." }`
200: same auth response; 401 invalid credentials.

## User/profile (Bearer token required)
### GET `/users/me`
200: `{ "id": "...", "fullName": "...", "email": "..." }`

### GET `/profile`
200: `{ "fullName": "...", "email": "...", "phone": null, "city": null, "targetRole": "Java Backend Developer", "experienceYears": 2.0, "skills": [] }`

### PUT `/profile`
Request: `{ "phone": "...", "city": "Hyderabad", "targetRole": "Java Backend Developer", "experienceYears": 2.5, "skills": ["Java","Spring Boot","Kafka"] }`
200: updated profile response.

## Planned contracts
- `POST /resumes` multipart file upload
- `GET /resumes`, `GET /resumes/{id}`, `DELETE /resumes/{id}`
- `POST /ats/analyze` `{ resumeId, jobDescription }`
- `GET /jobs?keyword=Java%20Backend&location=India&experienceMin=2&experienceMax=3`
- `POST /jobs/{jobId}/save`
- `POST /applications` `{ jobId, status, notes }`
