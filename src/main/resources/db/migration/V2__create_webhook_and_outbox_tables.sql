CREATE TABLE processed_webhook_events (
    id                UUID PRIMARY KEY,
    gateway           VARCHAR(32)  NOT NULL,
    external_event_id VARCHAR(128) NOT NULL,
    payment_id        UUID         NOT NULL,
    event_type        VARCHAR(32)  NOT NULL,
    processed_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_webhook_gateway_event UNIQUE (gateway, external_event_id)
);

CREATE TABLE outbox_events (
    id           UUID PRIMARY KEY,
    aggregate_id UUID        NOT NULL,
    tenant_id    VARCHAR(32) NOT NULL,
    event_type   VARCHAR(64) NOT NULL,
    payload      TEXT        NOT NULL,
    status       VARCHAR(32) NOT NULL,
    attempts     INT         NOT NULL DEFAULT 0,
    last_error   TEXT,
    created_at   TIMESTAMPTZ NOT NULL,
    sent_at      TIMESTAMPTZ
);

CREATE INDEX idx_outbox_pending_created ON outbox_events (status, created_at);
