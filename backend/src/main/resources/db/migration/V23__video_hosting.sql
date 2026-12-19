-- One ArvanCloud channel per teacher (created on their first upload) and the few site-wide video settings.
CREATE TABLE education.video_channel (
    account_id UUID         PRIMARY KEY,
    channel_id VARCHAR(64)  NOT NULL UNIQUE,
    title      VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE education.video_setting (
    name       VARCHAR(40)  PRIMARY KEY,
    value      VARCHAR(100) NOT NULL,
    changed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
