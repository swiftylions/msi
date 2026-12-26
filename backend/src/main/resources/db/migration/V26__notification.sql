-- A person's notifications. The text is not stored: the kind says what happened and the screen words it.
CREATE TABLE communication.notification (
    id           UUID         PRIMARY KEY,
    account_id   UUID         NOT NULL,
    kind         VARCHAR(40)  NOT NULL,
    course_id    UUID,
    course_title VARCHAR(200),
    note         VARCHAR(1000),
    created_at   TIMESTAMPTZ  NOT NULL,
    read_at      TIMESTAMPTZ
);
CREATE INDEX notification_account_idx ON communication.notification (account_id, created_at DESC);
CREATE INDEX notification_unread_idx ON communication.notification (account_id) WHERE read_at IS NULL;
