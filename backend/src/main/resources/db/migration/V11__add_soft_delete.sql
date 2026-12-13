ALTER TABLE education.course ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;
ALTER TABLE identity.user_account ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS course_active_owner_idx
    ON education.course (owner_account_id, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS user_account_active_created_idx
    ON identity.user_account (created_at DESC)
    WHERE deleted_at IS NULL;
