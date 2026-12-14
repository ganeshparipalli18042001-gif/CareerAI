-- Exactly one durable primary resume per account.
-- Store the original PDF/DOCX bytes and extracted text together.
CREATE TABLE primary_resumes (
    user_id UUID PRIMARY KEY REFERENCES app_users(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(150) NOT NULL,
    original_file BYTEA NOT NULL,
    parsed_text TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
