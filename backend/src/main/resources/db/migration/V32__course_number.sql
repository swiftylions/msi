-- Each course gets a number inside its owner's courses, 1, 2, 3 ... in the order they were made.
-- The number is never given out twice, even after the course is deleted: the counter only goes up.
ALTER TABLE education.course ADD COLUMN number INTEGER;

UPDATE education.course c
   SET number = r.n
  FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY owner_account_id ORDER BY created_at, id) AS n
          FROM education.course) r
 WHERE r.id = c.id;

ALTER TABLE education.course ALTER COLUMN number SET NOT NULL;
ALTER TABLE education.course ADD CONSTRAINT course_number_positive CHECK (number > 0);
CREATE UNIQUE INDEX course_owner_number_key ON education.course (owner_account_id, number);

CREATE TABLE education.course_counter (
    owner_account_id UUID    PRIMARY KEY,
    last_number      INTEGER NOT NULL CHECK (last_number >= 0)
);
INSERT INTO education.course_counter (owner_account_id, last_number)
SELECT owner_account_id, max(number) FROM education.course GROUP BY owner_account_id;
