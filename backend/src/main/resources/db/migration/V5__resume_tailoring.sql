ALTER TABLE resumes
    ADD COLUMN parent_resume_id UUID REFERENCES resumes(id) ON DELETE SET NULL;

CREATE INDEX idx_resumes_parent
    ON resumes(parent_resume_id);

CREATE TABLE resume_tailoring_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    resume_id UUID NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    job_title VARCHAR(200) NOT NULL,
    job_description TEXT NOT NULL,
    provider VARCHAR(40) NOT NULL,
    model VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'GENERATED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_tailoring_session_status
        CHECK (status IN ('GENERATED', 'APPLIED'))
);

CREATE INDEX idx_tailoring_sessions_user_created
    ON resume_tailoring_sessions(user_id, created_at DESC);

CREATE TABLE resume_tailoring_suggestions (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES resume_tailoring_sessions(id) ON DELETE CASCADE,
    target_path VARCHAR(160) NOT NULL,
    section VARCHAR(60) NOT NULL,
    original_text TEXT NOT NULL,
    suggested_text TEXT NOT NULL,
    rationale TEXT NOT NULL,
    evidence TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_tailoring_suggestion_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED'))
);

CREATE INDEX idx_tailoring_suggestions_session
    ON resume_tailoring_suggestions(session_id, created_at);
