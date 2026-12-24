-- A buyer's star rating (1-5) and optional comment on a course; one per account and course.
-- Staff remove a rating by marking it (never a hard delete), so who removed what stays visible
-- and the author cannot simply post it again.
CREATE TABLE marketplace.course_rating (
    id            UUID          PRIMARY KEY,
    course_id     UUID          NOT NULL,
    account_id    UUID          NOT NULL,
    rating        SMALLINT      NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment       VARCHAR(2000),
    created_at    TIMESTAMPTZ   NOT NULL,
    updated_at    TIMESTAMPTZ   NOT NULL,
    removed_at    TIMESTAMPTZ,
    removed_by    UUID,
    remove_reason VARCHAR(500),
    UNIQUE (course_id, account_id),
    CHECK ((removed_at IS NULL) = (removed_by IS NULL))
);
CREATE INDEX course_rating_course_idx ON marketplace.course_rating (course_id, created_at DESC);
CREATE INDEX course_rating_recent_idx ON marketplace.course_rating (created_at DESC);
