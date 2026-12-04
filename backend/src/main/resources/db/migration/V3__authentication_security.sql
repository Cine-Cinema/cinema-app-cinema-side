-- =====================================================================
-- V3 SAFE NON-DESTRUCTIVE AUTHENTICATION SECURITY MIGRATION
-- =====================================================================
-- Purpose:
--   Upgrades an existing V1/V2 PostgreSQL database to support:
--     1. Email verification status (cinema.email_verified, default FALSE)
--     2. Token revocation versioning (cinema.auth_version, default 0)
--     3. Single-use HMAC-SHA256 challenges (auth_challenge table)
--
-- Safety Notes:
--   - Safe and idempotent (IF NOT EXISTS) — does NOT drop or truncate tables.
--   - Does NOT automatically mark existing manager accounts as verified.
--     Existing unverified managers can request a verification link via
--     POST /api/auth/resend-verification (or the /resend-verification page).
--
-- How to execute manually against PostgreSQL:
--   docker exec -i cine-cinema-postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
--     < backend/src/main/resources/db/migration/V3__authentication_security.sql
-- =====================================================================

BEGIN;

-- 1. Add email verification flag (defaults to FALSE so no account bypasses verification)
ALTER TABLE cinema
    ADD COLUMN IF NOT EXISTS email_verified
    BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Add auth_version counter (incremented on password reset and server-side logout)
ALTER TABLE cinema
    ADD COLUMN IF NOT EXISTS auth_version
    BIGINT NOT NULL DEFAULT 0;

-- 3. Create single-use challenge store (hashes only, never raw OTPs or tokens)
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

-- 4. Indexes for invalidating older challenges and running scheduled 7-day cleanup
CREATE INDEX IF NOT EXISTS idx_auth_challenge_cinema_purpose
    ON auth_challenge(cinema_id, purpose);

CREATE INDEX IF NOT EXISTS idx_auth_challenge_expiration
    ON auth_challenge(expires_at);

CREATE INDEX IF NOT EXISTS idx_auth_challenge_consumed_at
    ON auth_challenge(consumed_at);

COMMIT;
