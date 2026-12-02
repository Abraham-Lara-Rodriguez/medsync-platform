CREATE TABLE appointment_outbox (
    event_id UUID PRIMARY KEY,
    appointment_id UUID NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    attempts INTEGER NOT NULL DEFAULT 0,
    published_at TIMESTAMPTZ
);

CREATE INDEX appointment_outbox_pending_idx
    ON appointment_outbox (next_attempt_at, created_at, event_id)
    WHERE published_at IS NULL;
