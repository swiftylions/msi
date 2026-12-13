ALTER TABLE education.course ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE identity.user_account ADD COLUMN deleted_at TIMESTAMPTZ;

CREATE INDEX course_active_owner_idx
    ON education.course (owner_account_id, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX user_account_active_created_idx
    ON identity.user_account (created_at DESC)
    WHERE deleted_at IS NULL;
