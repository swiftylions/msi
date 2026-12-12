-- Until now "REJECTED" meant "send it again"; that is NEEDS_CHANGES, and REJECTED becomes final.
ALTER TABLE marketplace.course_listing DROP CONSTRAINT course_listing_status_check;
UPDATE marketplace.course_listing SET status = 'NEEDS_CHANGES' WHERE status = 'REJECTED';
ALTER TABLE marketplace.course_listing ADD CONSTRAINT course_listing_status_check
    CHECK (status IN ('PENDING', 'NEEDS_CHANGES', 'PUBLISHED', 'REJECTED'));

-- Null until the owner picks one; required to submit.
ALTER TABLE education.course ADD COLUMN tier VARCHAR(16) CHECK (tier IN ('SILVER', 'GOLD', 'DIAMOND'));
