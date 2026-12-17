CREATE EXTENSION IF NOT EXISTS btree_gist;

-- One row per gym per hour. The CHECK constraint is the last line of defence against overbooking.
CREATE TABLE slot_inventory (
    gym_id     UUID        NOT NULL,
    slot_start TIMESTAMPTZ NOT NULL,
    capacity   INTEGER     NOT NULL CHECK (capacity > 0),
    reserved   INTEGER     NOT NULL DEFAULT 0,
    PRIMARY KEY (gym_id, slot_start),
    CONSTRAINT ck_slot_not_overbooked CHECK (reserved >= 0 AND reserved <= capacity)
);

CREATE TABLE bookings (
    id                  UUID PRIMARY KEY,
    customer_id         UUID          NOT NULL,
    gym_id              UUID          NOT NULL,
    owner_id            UUID          NOT NULL,
    gym_name            VARCHAR(120)  NOT NULL,
    time_zone           VARCHAR(50)   NOT NULL,
    start_at            TIMESTAMPTZ   NOT NULL,
    end_at              TIMESTAMPTZ   NOT NULL,
    hours               INTEGER       NOT NULL CHECK (hours BETWEEN 1 AND 4),
    amount              NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    currency            VARCHAR(3)    NOT NULL DEFAULT 'INR',
    status              VARCHAR(20)   NOT NULL
                        CHECK (status IN ('HELD','CONFIRMED','CANCELLED','EXPIRED')),
    refund_status       VARCHAR(20)   NOT NULL DEFAULT 'NONE'
                        CHECK (refund_status IN ('NONE','PENDING','REFUNDED')),
    cancel_cutoff_hours INTEGER       NOT NULL,
    hold_expires_at     TIMESTAMPTZ   NOT NULL,
    payment_id          UUID,
    payment_attempted   BOOLEAN       NOT NULL DEFAULT FALSE,
    idempotency_key     VARCHAR(80)   NOT NULL,
    request_hash        VARCHAR(64)   NOT NULL,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CHECK (end_at > start_at),
    CONSTRAINT ux_booking_idem UNIQUE (customer_id, idempotency_key),
    -- A customer cannot hold two active bookings that overlap in time.
    CONSTRAINT ex_customer_overlap EXCLUDE USING gist (
        customer_id WITH =, tstzrange(start_at, end_at) WITH &&
    ) WHERE (status IN ('HELD','CONFIRMED'))
);
CREATE INDEX ix_bookings_customer ON bookings (customer_id, start_at DESC);
CREATE INDEX ix_bookings_hold_expiry ON bookings (hold_expires_at) WHERE status = 'HELD';
CREATE INDEX ix_bookings_refund_pending ON bookings (id) WHERE refund_status = 'PENDING';
