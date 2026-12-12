-- What a reviewer changed, kept so the owner can see before and after.
CREATE TABLE marketplace.course_correction (
    id          UUID          PRIMARY KEY,
    course_id   UUID          NOT NULL REFERENCES marketplace.course_listing (course_id),
    reviewer_id UUID          NOT NULL,
    field       VARCHAR(20)   NOT NULL,
    old_value   VARCHAR(5000) NOT NULL,
    new_value   VARCHAR(5000) NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL
);
CREATE INDEX course_correction_course_idx ON marketplace.course_correction (course_id);
