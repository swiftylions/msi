-- Balances are never stored: they are always summed from these rows, so there is no number to tamper with.

-- One row per sale: what the site owes the seller, held until available_at.
CREATE TABLE payment_finance.seller_earning (
    order_id          UUID        PRIMARY KEY,
    seller_account_id UUID        NOT NULL,
    amount_rial       BIGINT      NOT NULL CHECK (amount_rial >= 0),
    available_at      TIMESTAMPTZ NOT NULL,
    reversed_at       TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL
);
CREATE INDEX seller_earning_seller_idx ON payment_finance.seller_earning (seller_account_id, created_at DESC);

-- The deposit wallet: refunds come in, purchases go out. It cannot be withdrawn.
CREATE TABLE payment_finance.wallet_entry (
    id              UUID        PRIMARY KEY,
    account_id      UUID        NOT NULL,
    order_id        UUID        NOT NULL,
    kind            VARCHAR(16) NOT NULL CHECK (kind IN ('REFUND', 'RETURNED_PAYMENT', 'PURCHASE')),
    amount_rial     BIGINT      NOT NULL CHECK ((kind = 'PURCHASE') = (amount_rial < 0) AND amount_rial <> 0),
    idempotency_key VARCHAR(80) NOT NULL UNIQUE,
    created_at      TIMESTAMPTZ NOT NULL
);
CREATE INDEX wallet_entry_account_idx ON payment_finance.wallet_entry (account_id, created_at DESC);
CREATE TRIGGER wallet_entry_append_only BEFORE UPDATE OR DELETE ON payment_finance.wallet_entry
    FOR EACH ROW EXECUTE FUNCTION payment_finance.ledger_is_append_only();

CREATE TABLE payment_finance.bank_account (
    account_id  UUID         PRIMARY KEY,
    iban_enc    VARCHAR(400) NOT NULL,
    iban_last4  VARCHAR(4)   NOT NULL,
    holder_enc  VARCHAR(800) NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL
);

-- A request keeps its own copy of the bank details it was made with.
CREATE TABLE payment_finance.withdrawal (
    id          UUID         PRIMARY KEY,
    account_id  UUID         NOT NULL,
    request_id  UUID         NOT NULL,
    amount_rial BIGINT       NOT NULL CHECK (amount_rial > 0),
    status      VARCHAR(16)  NOT NULL CHECK (status IN ('REQUESTED', 'PAID', 'REJECTED')),
    iban_enc    VARCHAR(400) NOT NULL,
    holder_enc  VARCHAR(800) NOT NULL,
    reference   VARCHAR(200),
    decided_by  UUID,
    decided_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ  NOT NULL,
    -- The same click sent twice is one withdrawal.
    UNIQUE (account_id, request_id)
);
CREATE INDEX withdrawal_status_idx ON payment_finance.withdrawal (status, created_at);

-- Append-only; the newest row is in force. NULL means no limit.
CREATE TABLE payment_finance.withdrawal_limit (
    id         UUID        PRIMARY KEY,
    min_rial   BIGINT      CHECK (min_rial > 0),
    max_rial   BIGINT      CHECK (max_rial > 0),
    created_by UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CHECK (min_rial IS NULL OR max_rial IS NULL OR min_rial <= max_rial)
);

-- A payout belongs to no order.
ALTER TABLE payment_finance.ledger_entry ALTER COLUMN order_id DROP NOT NULL;

-- A second or late payment that was given back leaves the review queue.
ALTER TABLE payment_finance.payment_attempt DROP CONSTRAINT payment_attempt_disposition_check;
ALTER TABLE payment_finance.payment_attempt ADD CONSTRAINT payment_attempt_disposition_check CHECK (disposition IN
    ('NONE', 'UNDECIDED', 'LATE_REVIEW', 'APPLIED', 'DUPLICATE', 'REJECTED', 'RETURNED'));
