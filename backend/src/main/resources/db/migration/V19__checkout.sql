-- One course per order. The price parts are a snapshot taken when the order is made.
CREATE TABLE commerce.purchase_order (
    id                  UUID        PRIMARY KEY,
    buyer_account_id    UUID        NOT NULL,
    seller_account_id   UUID        NOT NULL,
    course_id           UUID        NOT NULL,
    base_price_rial     BIGINT      NOT NULL CHECK (base_price_rial > 0),
    adjustment_bps      INT         NOT NULL,
    commission_bps      INT         NOT NULL,
    seller_share_rial   BIGINT      NOT NULL CHECK (seller_share_rial >= 0),
    platform_share_rial BIGINT      NOT NULL CHECK (platform_share_rial >= 0),
    amount_rial         BIGINT      NOT NULL CHECK (amount_rial > 0),
    status              VARCHAR(24) NOT NULL CHECK (status IN
        ('PENDING_PAYMENT', 'PAID', 'EXPIRED', 'CANCELLED', 'LATE_PAYMENT_REVIEW', 'REFUNDED')),
    created_at          TIMESTAMPTZ NOT NULL,
    expires_at          TIMESTAMPTZ NOT NULL,
    paid_at             TIMESTAMPTZ,
    CHECK (amount_rial = seller_share_rial + platform_share_rial)
);
CREATE INDEX purchase_order_buyer_idx ON commerce.purchase_order (buyer_account_id, created_at DESC);

-- One try at paying an order. Its id is the ResNum the gateway gets.
CREATE TABLE payment_finance.payment_attempt (
    id           UUID         PRIMARY KEY,
    order_id     UUID         NOT NULL,
    gateway      VARCHAR(8)   NOT NULL,
    amount_rial  BIGINT       NOT NULL CHECK (amount_rial > 0),
    token        VARCHAR(200),
    state        VARCHAR(24)  NOT NULL CHECK (state IN
        ('INITIATED', 'REDIRECTED', 'AWAITING_VERIFICATION', 'VERIFIED', 'FAILED', 'INITIATION_FAILED', 'UNRESOLVED')),
    amount_check VARCHAR(12)  NOT NULL CHECK (amount_check IN ('NOT_CHECKED', 'MATCH', 'MISMATCH')),
    disposition  VARCHAR(12)  NOT NULL CHECK (disposition IN
        ('NONE', 'UNDECIDED', 'LATE_REVIEW', 'APPLIED', 'DUPLICATE', 'REJECTED')),
    ref_num      VARCHAR(100),
    trace_no     VARCHAR(100),
    gateway_note VARCHAR(200),
    returned_at  TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL
);
CREATE INDEX payment_attempt_order_idx ON payment_finance.payment_attempt (order_id);
-- A bank reference pays for one attempt only, and an order is paid by one attempt only.
CREATE UNIQUE INDEX payment_attempt_ref_idx ON payment_finance.payment_attempt (gateway, ref_num)
    WHERE ref_num IS NOT NULL;
CREATE UNIQUE INDEX payment_attempt_applied_idx ON payment_finance.payment_attempt (order_id)
    WHERE disposition = 'APPLIED';

CREATE TABLE payment_finance.ledger_entry (
    id              UUID         PRIMARY KEY,
    order_id        UUID         NOT NULL,
    entry_type      VARCHAR(24)  NOT NULL CHECK (entry_type IN
        ('SALE_RECEIPT', 'PLATFORM_FEE', 'SELLER_OBLIGATION', 'REFUND_REVERSAL', 'PAYOUT')),
    account_id      UUID,
    amount_rial     BIGINT       NOT NULL,
    idempotency_key VARCHAR(80)  NOT NULL UNIQUE,
    created_at      TIMESTAMPTZ  NOT NULL
);

-- Money history is only ever added to; a correction is a new, reversing entry.
CREATE FUNCTION payment_finance.ledger_is_append_only() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'ledger entries cannot be changed or removed';
END $$;
CREATE TRIGGER ledger_entry_append_only BEFORE UPDATE OR DELETE ON payment_finance.ledger_entry
    FOR EACH ROW EXECUTE FUNCTION payment_finance.ledger_is_append_only();
