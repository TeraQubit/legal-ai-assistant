ALTER TABLE IF EXISTS app_users
ADD COLUMN IF NOT EXISTS failed_login_attempts INTEGER NOT NULL DEFAULT 0;

ALTER TABLE IF EXISTS app_users
ADD COLUMN IF NOT EXISTS lockout_end_time TIMESTAMP;

ALTER TABLE IF EXISTS app_users
ADD COLUMN IF NOT EXISTS password_updated_at TIMESTAMP;

DO $$
BEGIN
	IF to_regclass('public.app_users') IS NOT NULL THEN
		CREATE INDEX IF NOT EXISTS idx_users_lockout
			ON app_users(username, lockout_end_time)
			WHERE lockout_end_time IS NOT NULL;

		CREATE INDEX IF NOT EXISTS idx_users_password_updated
			ON app_users(password_updated_at)
			WHERE password_updated_at IS NULL;
	END IF;
END $$;
