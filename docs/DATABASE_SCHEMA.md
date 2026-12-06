# Database Schema — target model

Phase 1 migrations create `app_users` and `user_profiles`.

Planned Phase 2–4 tables:
- `resumes(id, user_id, title, original_file_name, storage_key, parsed_text, is_primary, created_at, updated_at)`
- `resume_sections(id, resume_id, section_type, sort_order, content_json)`
- `job_descriptions(id, user_id, title, company, raw_text, extracted_requirements_json, created_at)`
- `ats_analyses(id, user_id, resume_id, job_description_id, overall_score, skills_score, experience_score, keyword_score, findings_json, created_at)`
- `jobs(id, provider, external_job_id, title, company, location, description, apply_url, employment_type, experience_min, experience_max, posted_at, fetched_at, UNIQUE(provider, external_job_id))`
- `saved_jobs(id, user_id, job_id, created_at, UNIQUE(user_id, job_id))`
- `applications(id, user_id, job_id, resume_id, status, applied_at, next_action_at, notes, created_at, updated_at)`
- `audit_events(id, user_id, event_type, metadata_json, created_at)`

Design rules:
1. Every personal record is scoped by `user_id`.
2. Never trust a user-supplied user ID; derive it from the verified JWT.
3. Store uploaded files in private object storage, not a public bucket.
4. Keep job provider attribution and original apply URL.
5. ATS scores must explain evidence and missing requirements; never claim guaranteed recruiter outcomes.
