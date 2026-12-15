-- A refund now reverses each part of its sale with its own append-only entry, so the books of an order can be
-- rebuilt from the ledger alone. Older refunds keep their single REFUND_REVERSAL.
ALTER TABLE payment_finance.ledger_entry DROP CONSTRAINT ledger_entry_entry_type_check;
ALTER TABLE payment_finance.ledger_entry ADD CONSTRAINT ledger_entry_entry_type_check CHECK (entry_type IN
    ('SALE_RECEIPT', 'PLATFORM_FEE', 'SELLER_OBLIGATION', 'REFUND_REVERSAL', 'PAYOUT',
     'RECEIPT_REVERSAL', 'FEE_REVERSAL', 'OBLIGATION_REVERSAL'));
CREATE INDEX ledger_entry_order_idx ON payment_finance.ledger_entry (order_id) WHERE order_id IS NOT NULL;
