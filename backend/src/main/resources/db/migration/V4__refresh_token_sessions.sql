BEGIN;

CREATE TABLE IF NOT EXISTS refresh_token_session (

                                                     id UUID PRIMARY KEY,

                                                     cinema_id BIGINT NOT NULL
                                                     REFERENCES cinema(id)
    ON DELETE CASCADE,

    token_hash VARCHAR(64) NOT NULL UNIQUE,

    auth_version BIGINT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL,

    expires_at TIMESTAMPTZ NOT NULL,

    CHECK (expires_at > created_at)

    );

CREATE INDEX IF NOT EXISTS idx_refresh_session_cinema
    ON refresh_token_session(cinema_id);

CREATE INDEX IF NOT EXISTS idx_refresh_session_expiry
    ON refresh_token_session(expires_at);

COMMIT;