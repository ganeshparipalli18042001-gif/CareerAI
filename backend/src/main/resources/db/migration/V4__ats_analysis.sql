CREATE TABLE job_descriptions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    company_name VARCHAR(200),
    description TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_job_descriptions_user_created
    ON job_descriptions(user_id, created_at DESC);

CREATE TABLE ats_analyses (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    resume_id UUID NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    job_description_id UUID NOT NULL REFERENCES job_descriptions(id) ON DELETE CASCADE,
    overall_score NUMERIC(5,2) NOT NULL,
    analysis_result JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ats_overall_score CHECK (overall_score >= 0 AND overall_score <= 100)
);

CREATE INDEX idx_ats_analyses_user_created
    ON ats_analyses(user_id, created_at DESC);
CREATE INDEX idx_ats_analyses_resume
    ON ats_analyses(resume_id);

CREATE TABLE ats_recommendations (
    id UUID PRIMARY KEY,
    analysis_id UUID NOT NULL REFERENCES ats_analyses(id) ON DELETE CASCADE,
    category VARCHAR(50) NOT NULL,
    recommendation TEXT NOT NULL,
    source_evidence TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ats_recommendation_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED'))
);

CREATE INDEX idx_ats_recommendations_analysis
    ON ats_recommendations(analysis_id);
