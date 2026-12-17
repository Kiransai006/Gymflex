CREATE TABLE commission_settings (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    rate_percent NUMERIC(5,2) NOT NULL CHECK (rate_percent BETWEEN 0 AND 50),
    set_by       UUID,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
-- Starting rate. Administrators append new rows; history is never rewritten.
INSERT INTO commission_settings (rate_percent) VALUES (10.00);

CREATE TABLE payments (
    id                UUID PRIMARY KEY,
    booking_id        UUID          NOT NULL,
    customer_id       UUID          NOT NULL,
    gym_id            UUID          NOT NULL,
    owner_id          UUID          NOT NULL,
    amount            NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    currency          VARCHAR(3)    NOT NULL,
    commission_rate   NUMERIC(5,2)  NOT NULL,
    commission_amount NUMERIC(12,2) NOT NULL CHECK (commission_amount >= 0),
    owner_amount      NUMERIC(12,2) NOT NULL CHECK (owner_amount >= 0),
    method            VARCHAR(20)   NOT NULL CHECK (method IN ('UPI','DEBIT_CARD','CREDIT_CARD','NET_BANKING','WALLET')),
    status            VARCHAR(20)   NOT NULL CHECK (status IN ('SUCCEEDED','FAILED','REFUNDED')),
    provider          VARCHAR(20)   NOT NULL,
    provider_ref      VARCHAR(80)   NOT NULL UNIQUE,
    idempotency_key   VARCHAR(160)  NOT NULL UNIQUE,
    request_hash      VARCHAR(64)   NOT NULL,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    refunded_at       TIMESTAMPTZ,
    CONSTRAINT ck_split CHECK (commission_amount + owner_amount = amount)
);
-- A booking can be charged successfully only once, whatever idempotency keys are used.
CREATE UNIQUE INDEX ux_payment_one_charge ON payments (booking_id) WHERE status IN ('SUCCEEDED','REFUNDED');
