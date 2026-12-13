-- Short items shown on the course page, one per line.
ALTER TABLE education.course
    ADD COLUMN learning_outcomes VARCHAR(2100) NOT NULL DEFAULT '',
    ADD COLUMN requirements VARCHAR(2100) NOT NULL DEFAULT '',
    ADD COLUMN target_audience VARCHAR(2100) NOT NULL DEFAULT '';
