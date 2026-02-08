-- Enable pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- Create users table
CREATE TABLE IF NOT EXISTS app_users (
	id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
	username VARCHAR(50) NOT NULL UNIQUE,
	password VARCHAR(255) NOT NULL,
	enabled BOOLEAN DEFAULT TRUE,
	created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
	last_login_at TIMESTAMP,
	failed_login_attempts INTEGER NOT NULL DEFAULT 0,
	lockout_end_time TIMESTAMP,
	password_updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_users_username ON app_users(username);
CREATE INDEX IF NOT EXISTS idx_users_lockout ON app_users(username, lockout_end_time) WHERE lockout_end_time IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_users_password_updated ON app_users(password_updated_at) WHERE password_updated_at IS NULL;

-- Insert default MVP user (username: admin, password: legal-ai-2024)
INSERT INTO app_users (username, password, enabled, created_at)
VALUES (
	'admin',
	'legal-ai-2024',
	TRUE,
	CURRENT_TIMESTAMP
) ON CONFLICT (username) DO NOTHING;
