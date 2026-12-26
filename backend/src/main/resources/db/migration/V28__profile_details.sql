-- Public profile: what a person does, an optional birth year, two pictures, links, and followers.
-- The pictures are file keys; the files are made by the backend (never a user's file name).
ALTER TABLE identity.user_profile
    ADD COLUMN activity   VARCHAR(60)  NOT NULL DEFAULT '',
    -- Persian (Jalali) year, which is what people here know; shown only when show_age is on.
    ADD COLUMN birth_year SMALLINT,
    ADD COLUMN show_age   BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN avatar_key VARCHAR(200),
    ADD COLUMN header_key VARCHAR(200),
    ADD CONSTRAINT user_profile_birth_year_range CHECK (birth_year IS NULL OR birth_year BETWEEN 1300 AND 1500),
    ADD CONSTRAINT user_profile_age_needs_year CHECK (NOT show_age OR birth_year IS NOT NULL);

CREATE TABLE identity.profile_link (
    account_id UUID         NOT NULL REFERENCES identity.user_profile (account_id) ON DELETE CASCADE,
    kind       VARCHAR(20)  NOT NULL,
    url        VARCHAR(200) NOT NULL,
    PRIMARY KEY (account_id, kind),
    CONSTRAINT profile_link_https CHECK (url LIKE 'https://%')
);

CREATE TABLE identity.profile_follow (
    follower_account_id UUID        NOT NULL REFERENCES identity.user_account (id) ON DELETE CASCADE,
    followed_account_id UUID        NOT NULL REFERENCES identity.user_account (id) ON DELETE CASCADE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (follower_account_id, followed_account_id),
    CONSTRAINT profile_follow_not_self CHECK (follower_account_id <> followed_account_id)
);
CREATE INDEX profile_follow_followed_idx ON identity.profile_follow (followed_account_id);
