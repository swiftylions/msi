ALTER TABLE education.course
    ADD COLUMN deleted_by_account_id UUID,
    ADD COLUMN deletion_internal_report VARCHAR(2000),
    ADD COLUMN deletion_owner_message VARCHAR(1000),
    ADD COLUMN allow_owner_edit_after_restore BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX course_trash_deleted_at_idx
    ON education.course (deleted_at)
    WHERE deleted_at IS NOT NULL;
