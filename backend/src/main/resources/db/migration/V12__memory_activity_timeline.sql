CREATE TABLE memory_activity_event (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_account(id) ON DELETE CASCADE,
    kind VARCHAR(24) NOT NULL CHECK (kind IN ('PROFILE_EDITED', 'PREFERENCE_LEARNED', 'DISCOVERY_ACCEPTED')),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_activity_recent
    ON memory_activity_event (user_id, occurred_at DESC, id DESC);
