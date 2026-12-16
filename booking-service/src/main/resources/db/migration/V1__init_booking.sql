CREATE TABLE IF NOT EXISTS bookings (
    id              UUID PRIMARY KEY,
    idempotency_key VARCHAR(128)   NOT NULL UNIQUE,
    user_id         VARCHAR(100)   NOT NULL,
    event_id        UUID           NOT NULL,
    tier_id         UUID           NOT NULL,
    event_category  VARCHAR(80)    NOT NULL,
    quantity        INT            NOT NULL CHECK (quantity > 0),
    unit_price      NUMERIC(14, 2) NOT NULL CHECK (unit_price >= 0),
    total_amount    NUMERIC(14, 2) NOT NULL CHECK (total_amount >= 0),
    status          VARCHAR(32)    NOT NULL,
    failure_reason  TEXT,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_bookings_event_status_created ON bookings (event_id, status, created_at);
CREATE INDEX IF NOT EXISTS idx_bookings_user_created ON bookings (user_id, created_at);
