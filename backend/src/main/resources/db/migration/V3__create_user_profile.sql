CREATE TABLE identity.user_profile (
    account_id   UUID         PRIMARY KEY REFERENCES identity.user_account (id),
    username     VARCHAR(30)  NOT NULL UNIQUE CHECK (username ~ '^[a-z][a-z0-9_]{2,29}$'),
    display_name VARCHAR(60)  NOT NULL,
    bio          VARCHAR(500) NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL
);
