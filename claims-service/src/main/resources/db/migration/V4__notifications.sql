CREATE TABLE notifications (
    id         UUID PRIMARY KEY,
    event_id   UUID NOT NULL UNIQUE,      -- makes the listener idempotent
    claim_id   UUID NOT NULL REFERENCES claims(id),
    event_type VARCHAR(30) NOT NULL,
    recipient  VARCHAR(64) NOT NULL,
    message    TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_recipient ON notifications(recipient, created_at DESC);