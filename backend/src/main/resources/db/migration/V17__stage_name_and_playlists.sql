ALTER TABLE identity.user_profile ADD COLUMN stage_name VARCHAR(60) NOT NULL DEFAULT '';

-- A user's own lists, plus one row per built-in list once it holds something or its visibility is chosen.
CREATE TABLE marketplace.playlist (
    id          UUID         PRIMARY KEY,
    account_id  UUID         NOT NULL,
    kind        VARCHAR(16)  NOT NULL CHECK (kind IN ('CUSTOM', 'FAVORITES', 'PURCHASED', 'UPLOADED')),
    title       VARCHAR(100) CHECK ((kind = 'CUSTOM') = (title IS NOT NULL)),
    visibility  VARCHAR(16)  NOT NULL CHECK (visibility IN ('PRIVATE', 'PUBLIC')),
    created_at  TIMESTAMPTZ  NOT NULL
);
CREATE INDEX playlist_account_idx ON marketplace.playlist (account_id);
CREATE UNIQUE INDEX playlist_one_built_in_idx ON marketplace.playlist (account_id, kind) WHERE kind <> 'CUSTOM';

-- Only favorites and custom lists have items; the other two are read from where the courses already are.
CREATE TABLE marketplace.playlist_item (
    id           UUID        PRIMARY KEY,
    playlist_id  UUID        NOT NULL REFERENCES marketplace.playlist (id) ON DELETE CASCADE,
    course_id    UUID        NOT NULL,
    position     INT         NOT NULL,
    added_at     TIMESTAMPTZ NOT NULL,
    UNIQUE (playlist_id, course_id)
);
