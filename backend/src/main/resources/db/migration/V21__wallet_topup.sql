-- Charging the deposit wallet through the bank. The topup id plays the order's part for its payment attempt.
CREATE TABLE payment_finance.wallet_topup (
    id          UUID        PRIMARY KEY,
    account_id  UUID        NOT NULL,
    amount_rial BIGINT      NOT NULL CHECK (amount_rial > 0),
    created_at  TIMESTAMPTZ NOT NULL
);
CREATE INDEX wallet_topup_account_idx ON payment_finance.wallet_topup (account_id, created_at DESC);

ALTER TABLE payment_finance.wallet_entry DROP CONSTRAINT wallet_entry_kind_check;
ALTER TABLE payment_finance.wallet_entry ADD CONSTRAINT wallet_entry_kind_check
    CHECK (kind IN ('REFUND', 'RETURNED_PAYMENT', 'PURCHASE', 'TOPUP'));
