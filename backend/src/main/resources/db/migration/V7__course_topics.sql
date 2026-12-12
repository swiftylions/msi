CREATE TABLE education.course_topic (
    course_id UUID        NOT NULL REFERENCES education.course (id),
    name      VARCHAR(60) NOT NULL,
    PRIMARY KEY (course_id, name)
);
INSERT INTO education.course_topic (course_id, name) SELECT id, topic FROM education.course;
ALTER TABLE education.course DROP COLUMN topic;
