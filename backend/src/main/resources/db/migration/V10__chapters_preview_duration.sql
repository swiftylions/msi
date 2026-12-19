CREATE TABLE education.chapter (
    id        UUID         PRIMARY KEY,
    course_id UUID         NOT NULL REFERENCES education.course (id),
    title     VARCHAR(150) NOT NULL,
    position  INT          NOT NULL
);
CREATE INDEX chapter_course_idx ON education.chapter (course_id, position);

-- Existing lessons go into one chapter, which takes the course's id (already a UUIDv7).
INSERT INTO education.chapter (id, course_id, title, position)
SELECT c.id, c.id, 'فصل ۱', 1 FROM education.course c
WHERE EXISTS (SELECT 1 FROM education.lesson l WHERE l.course_id = c.id);

ALTER TABLE education.lesson
    ADD COLUMN chapter_id       UUID    REFERENCES education.chapter (id),
    ADD COLUMN is_preview       BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN duration_seconds INT;
UPDATE education.lesson SET chapter_id = course_id;
ALTER TABLE education.lesson ALTER COLUMN chapter_id SET NOT NULL;
