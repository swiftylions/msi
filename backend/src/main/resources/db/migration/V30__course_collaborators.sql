-- A sale can now pay several people: one earning row per person per order.
ALTER TABLE payment_finance.seller_earning DROP CONSTRAINT seller_earning_pkey;
ALTER TABLE payment_finance.seller_earning ADD PRIMARY KEY (order_id, seller_account_id);

-- Up to four people besides the course's owner share what the course earns (the seller's part, not the site's fee).
-- The owner keeps the rest. The course and the people are named by id only: no foreign key across modules.
CREATE TABLE marketplace.course_collaborator (
    course_id  UUID        NOT NULL,
    account_id UUID        NOT NULL,
    share_bp   INTEGER     NOT NULL CHECK (share_bp BETWEEN 1 AND 9999),
    status     VARCHAR(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (course_id, account_id)
);
CREATE INDEX course_collaborator_account_idx ON marketplace.course_collaborator (account_id);
