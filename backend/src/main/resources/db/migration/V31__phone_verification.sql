-- Codes sent by SMS to confirm a phone number at registration. Only a hash of the code is kept.
CREATE TABLE identity.phone_verification (
    id              UUID        PRIMARY KEY,
    phone           VARCHAR(20) NOT NULL,
    code_hash       CHAR(64)    NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    failed_attempts SMALLINT    NOT NULL DEFAULT 0,
    used_at         TIMESTAMPTZ
);
CREATE INDEX phone_verification_phone_idx ON identity.phone_verification (phone, created_at);

-- Texts the site sends, editable by the owner. {code} and {domain} are filled in when a message is sent.
CREATE TABLE identity.sms_text (
    name       VARCHAR(30)  PRIMARY KEY,
    body       VARCHAR(500) NOT NULL,
    changed_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
-- The last line "@domain #code" is what lets Chrome on Android read the code by itself (WebOTP).
INSERT INTO identity.sms_text (name, body) VALUES
    ('VERIFY', E'کد تأیید مدرسه موسیقی ایران: {code}\n\n@{domain} #{code}');
