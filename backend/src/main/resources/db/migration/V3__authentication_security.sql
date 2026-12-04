ALTER TABLE cinema
    ADD COLUMN IF NOT EXISTS email_verified
    BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE cinema
    ADD COLUMN IF NOT EXISTS auth_version
    BIGINT NOT NULL DEFAULT 0;


CREATE TABLE IF NOT EXISTS auth_challenge (

                                              id UUID PRIMARY KEY,

                                              cinema_id BIGINT NOT NULL
                                              REFERENCES cinema(id)
    ON DELETE CASCADE,

    purpose VARCHAR(30) NOT NULL,

    target_email VARCHAR(100) NOT NULL,

    secret_digest VARCHAR(64) NOT NULL,

    auth_version BIGINT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL
    DEFAULT CURRENT_TIMESTAMP,

    expires_at TIMESTAMPTZ NOT NULL,

    consumed_at TIMESTAMPTZ,

    failed_attempts INTEGER NOT NULL DEFAULT 0,

    CHECK (
              purpose IN (
              'VERIFY_EMAIL',
              'RESET_PASSWORD',
              'LOGIN_OTP'
                         )
    ),

    CHECK (failed_attempts >= 0),

    CHECK (expires_at > created_at)

    );




CREATE INDEX IF NOT EXISTS idx_auth_challenge_cinema_purpose
    ON auth_challenge(cinema_id, purpose);


CREATE INDEX IF NOT EXISTS idx_auth_challenge_expiration
    ON auth_challenge(expires_at);