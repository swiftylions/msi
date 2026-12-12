CREATE TABLE education.lesson (
    id          UUID         PRIMARY KEY,
    course_id   UUID         NOT NULL REFERENCES education.course (id),
    title       VARCHAR(120) NOT NULL,
    position    INT          NOT NULL,
    -- Relative to the storage root, so files can move to another store unchanged.
    video_key   VARCHAR(200),
    video_name  VARCHAR(255),
    video_bytes BIGINT
);
CREATE INDEX lesson_course_idx ON education.lesson (course_id, position);
