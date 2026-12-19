-- Deletion used to be one thing. It is now three: the owner's trash (never-published courses),
-- the owner's archive (published courses) and a staff suspension. None of them changes the listing status.
ALTER TABLE marketplace.course_listing ADD COLUMN first_published_at TIMESTAMPTZ;
UPDATE marketplace.course_listing
SET first_published_at = COALESCE(reviewed_at, submitted_at)
WHERE status = 'PUBLISHED';

ALTER TABLE education.course
    ADD COLUMN archived_at TIMESTAMPTZ,
    ADD COLUMN suspended_at TIMESTAMPTZ,
    ADD COLUMN suspended_by_account_id UUID,
    ADD COLUMN suspension_report VARCHAR(2000),
    ADD COLUMN suspension_message VARCHAR(1000);

-- Staff deletions become suspensions.
UPDATE education.course
SET suspended_at = deleted_at,
    suspended_by_account_id = deleted_by_account_id,
    suspension_report = deletion_internal_report,
    suspension_message = deletion_owner_message,
    deleted_at = NULL
WHERE deleted_at IS NOT NULL AND deleted_by_account_id IS DISTINCT FROM owner_account_id;

-- Published courses in an owner's trash become archived. A one-off data move across schemas.
UPDATE education.course c
SET archived_at = c.deleted_at, deleted_at = NULL
FROM marketplace.course_listing l
WHERE l.course_id = c.id AND l.first_published_at IS NOT NULL AND c.deleted_at IS NOT NULL;

ALTER TABLE education.course
    DROP COLUMN deleted_by_account_id,
    DROP COLUMN deletion_internal_report,
    DROP COLUMN deletion_owner_message,
    DROP COLUMN allow_owner_edit_after_restore;

CREATE INDEX course_suspended_idx ON education.course (suspended_at) WHERE suspended_at IS NOT NULL;

-- Append only. No foreign key, so the history outlives a purged course.
CREATE TABLE education.course_event (
    id               UUID          PRIMARY KEY,
    course_id        UUID          NOT NULL,
    actor_account_id UUID,
    action           VARCHAR(20)   NOT NULL,
    note             VARCHAR(2000),
    created_at       TIMESTAMPTZ   NOT NULL
);
CREATE INDEX course_event_course_idx ON education.course_event (course_id, created_at);

-- Accounts are suspended and reactivated, not deleted.
ALTER TABLE identity.user_account
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED'));
UPDATE identity.user_account SET status = 'SUSPENDED' WHERE deleted_at IS NOT NULL;
ALTER TABLE identity.user_account DROP COLUMN deleted_at;
CREATE INDEX user_account_created_idx ON identity.user_account (created_at DESC);
CREATE INDEX user_account_inactive_idx ON identity.user_account (id) WHERE status <> 'ACTIVE';

CREATE TABLE identity.account_event (
    id               UUID          PRIMARY KEY,
    account_id       UUID          NOT NULL REFERENCES identity.user_account (id),
    actor_account_id UUID          NOT NULL,
    action           VARCHAR(20)   NOT NULL,
    note             VARCHAR(1000),
    created_at       TIMESTAMPTZ   NOT NULL
);
CREATE INDEX account_event_account_idx ON identity.account_event (account_id, created_at);
