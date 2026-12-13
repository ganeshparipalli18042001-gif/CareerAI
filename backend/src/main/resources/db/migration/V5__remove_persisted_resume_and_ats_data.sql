-- Resume content and ATS history are no longer persisted.
-- Drop dependent tables first so existing uploaded resume text and analysis history
-- are removed from the database as part of this privacy-first migration.
DROP TABLE IF EXISTS ats_recommendations;
DROP TABLE IF EXISTS ats_analyses;
DROP TABLE IF EXISTS job_descriptions;
DROP TABLE IF EXISTS resumes;
