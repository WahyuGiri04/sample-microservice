CREATE TABLE IF NOT EXISTS events (
    id                          UUID PRIMARY KEY,
    title                       VARCHAR(200) NOT NULL,
    description                 TEXT,
    venue                       VARCHAR(200) NOT NULL,
    category                    VARCHAR(80)  NOT NULL,
    event_date                  TIMESTAMPTZ  NOT NULL,
    flash_sale                  BOOLEAN      NOT NULL DEFAULT FALSE,
    flash_sale_discount_percent INT          NOT NULL DEFAULT 0 CHECK (flash_sale_discount_percent BETWEEN 0 AND 90),
    status                      VARCHAR(32)  NOT NULL DEFAULT 'PUBLISHED',
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS ticket_tiers (
    id              UUID PRIMARY KEY,
    event_id        UUID           NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    name            VARCHAR(100)   NOT NULL,
    price           NUMERIC(14, 2) NOT NULL CHECK (price >= 0),
    total_quota     INT            NOT NULL CHECK (total_quota > 0),
    available_quota INT            NOT NULL CHECK (available_quota >= 0 AND available_quota <= total_quota),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_events_category_date ON events (category, event_date);
CREATE INDEX IF NOT EXISTS idx_ticket_tiers_event_id ON ticket_tiers (event_id);
