-- The actor is already in course_event; the two indexes serve no query worth one at this size.
-- To undo, add a new migration (never delete or edit an applied one):
--   ALTER TABLE education.course ADD COLUMN suspended_by_account_id UUID;
--   CREATE INDEX course_suspended_idx ON education.course (suspended_at) WHERE suspended_at IS NOT NULL;
--   CREATE INDEX user_account_inactive_idx ON identity.user_account (id) WHERE status <> 'ACTIVE';
-- The dropped column's values can be recovered from course_event rows with action 'SUSPENDED'.
ALTER TABLE education.course DROP COLUMN suspended_by_account_id;
DROP INDEX education.course_suspended_idx;
DROP INDEX identity.user_account_inactive_idx;
