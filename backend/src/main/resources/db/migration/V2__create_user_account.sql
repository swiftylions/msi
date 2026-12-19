CREATE TABLE identity.user_account (
    id                UUID         PRIMARY KEY,
    phone             VARCHAR(16)  NOT NULL UNIQUE CHECK (phone ~ '^\+[1-9][0-9]{7,14}$'),
    password_hash     VARCHAR(100) NOT NULL,
    account_type      VARCHAR(16)  NOT NULL CHECK (account_type IN ('INDIVIDUAL', 'SCHOOL')),
    staff_role        VARCHAR(16)  CHECK (staff_role IN ('OWNER', 'ADMIN', 'SUPPORT', 'ACCOUNTANT')),
    -- NULL until SMS verification exists.
    phone_verified_at TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL
);
