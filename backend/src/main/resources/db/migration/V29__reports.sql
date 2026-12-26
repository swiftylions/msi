-- Reports from users about a profile, a course or a rating. The target is named by id and a label kept at report time,
-- so staff still see what was reported after it changes; there is no foreign key across modules.
CREATE TABLE communication.report (
    id                  UUID         PRIMARY KEY,
    reporter_account_id UUID         NOT NULL,
    target_kind         VARCHAR(20)  NOT NULL CHECK (target_kind IN ('PROFILE', 'COURSE', 'RATING')),
    target_id           UUID         NOT NULL,
    target_label        VARCHAR(200) NOT NULL,
    reason              VARCHAR(20)  NOT NULL CHECK (reason IN ('SPAM', 'ABUSIVE', 'INAPPROPRIATE', 'COPYRIGHT', 'OTHER')),
    note                VARCHAR(500) NOT NULL DEFAULT '',
    status              VARCHAR(20)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED')),
    created_at          TIMESTAMPTZ  NOT NULL,
    handled_by          UUID,
    handled_at          TIMESTAMPTZ,
    CONSTRAINT report_once_per_person UNIQUE (reporter_account_id, target_kind, target_id)
);
CREATE INDEX report_status_idx ON communication.report (status, created_at DESC);
