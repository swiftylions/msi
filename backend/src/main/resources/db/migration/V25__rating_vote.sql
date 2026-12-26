-- "Was this review helpful": one thumbs-up (1) or thumbs-down (-1) per account and rating.
CREATE TABLE marketplace.rating_vote (
    id         UUID        PRIMARY KEY,
    rating_id  UUID        NOT NULL REFERENCES marketplace.course_rating (id) ON DELETE CASCADE,
    account_id UUID        NOT NULL,
    vote       SMALLINT    NOT NULL CHECK (vote IN (-1, 1)),
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (rating_id, account_id)
);
