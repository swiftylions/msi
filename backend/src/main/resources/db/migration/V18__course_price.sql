-- The publisher's own price per course, and the two site-wide percentages with their history.
CREATE TABLE marketplace.course_price (
    course_id       UUID        PRIMARY KEY,
    base_price_rial BIGINT      NOT NULL CHECK (base_price_rial BETWEEN 1 AND 1000000000000),
    updated_at      TIMESTAMPTZ NOT NULL
);

-- Append-only: the newest row is in force. No row means nothing has a price yet.
CREATE TABLE marketplace.price_setting (
    id             UUID        PRIMARY KEY,
    commission_bps INT         NOT NULL CHECK (commission_bps BETWEEN 0 AND 10000),
    adjustment_bps INT         NOT NULL CHECK (adjustment_bps BETWEEN -9999 AND 100000),
    changed_by     UUID        NOT NULL,
    changed_at     TIMESTAMPTZ NOT NULL
);
