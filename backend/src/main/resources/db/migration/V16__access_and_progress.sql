-- The only authority on who may watch a course in full. PURCHASE arrives with the payment flow.
CREATE TABLE entitlement.entitlement (
    id           UUID         PRIMARY KEY,
    account_id   UUID         NOT NULL,
    course_id    UUID         NOT NULL,
    source_type  VARCHAR(16)  NOT NULL CHECK (source_type IN ('ADMIN_GRANT', 'PURCHASE')),
    source_ref   UUID         NOT NULL,
    status       VARCHAR(16)  NOT NULL CHECK (status IN ('ACTIVE', 'REVOKED')),
    granted_by   UUID,
    granted_at   TIMESTAMPTZ  NOT NULL,
    revoked_by   UUID,
    revoked_at   TIMESTAMPTZ,
    UNIQUE (source_type, source_ref)
);
CREATE UNIQUE INDEX entitlement_one_active_idx
    ON entitlement.entitlement (account_id, course_id) WHERE status = 'ACTIVE';

CREATE TABLE education.lesson_progress (
    id                    UUID         PRIMARY KEY,
    account_id            UUID         NOT NULL,
    course_id             UUID         NOT NULL,
    lesson_id             UUID         NOT NULL,
    last_position_seconds INT          NOT NULL CHECK (last_position_seconds >= 0),
    first_started_at      TIMESTAMPTZ  NOT NULL,
    last_watched_at       TIMESTAMPTZ  NOT NULL,
    completed_at          TIMESTAMPTZ,
    UNIQUE (account_id, lesson_id)
);
CREATE INDEX lesson_progress_course_idx ON education.lesson_progress (account_id, course_id);
