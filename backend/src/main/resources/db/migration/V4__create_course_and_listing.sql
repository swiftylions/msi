-- owner_account_id and course_id are plain ids: no cross-module foreign keys.
CREATE TABLE education.course (
    id               UUID          PRIMARY KEY,
    owner_account_id UUID          NOT NULL,
    title            VARCHAR(120)  NOT NULL,
    topic            VARCHAR(60)   NOT NULL,
    course_type      VARCHAR(16)   NOT NULL CHECK (course_type IN ('SHORT', 'COMPREHENSIVE', 'PROFESSIONAL')),
    level            VARCHAR(16)   NOT NULL CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    description      VARCHAR(5000) NOT NULL,
    editable         BOOLEAN       NOT NULL,
    version          BIGINT        NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL
);
CREATE INDEX course_owner_idx ON education.course (owner_account_id);

CREATE TABLE marketplace.course_listing (
    course_id    UUID         PRIMARY KEY,
    status       VARCHAR(16)  NOT NULL CHECK (status IN ('PENDING', 'PUBLISHED', 'REJECTED')),
    review_note  VARCHAR(1000),
    reviewer_id  UUID,
    submitted_at TIMESTAMPTZ  NOT NULL,
    reviewed_at  TIMESTAMPTZ,
    version      BIGINT       NOT NULL
);
CREATE INDEX course_listing_status_idx ON marketplace.course_listing (status, submitted_at);
