-- =====================================================================
-- CINE CINEMA — COMPLETE POSTGRESQL SCHEMA (FRESH DATABASE INSTALL)
-- =====================================================================
-- Purpose:
--   Creates all tables, foreign keys, check constraints, and indexes
--   required by the Cinema-Side Spring Boot backend on a fresh database.
--
-- Important:
--   - application.properties sets spring.jpa.hibernate.ddl-auto=none and
--     spring.sql.init.mode=never, so tables are managed manually via psql.
--   - For UPGRADING an existing database that already ran V1/V2, run:
--     backend/src/main/resources/db/migration/V3__authentication_security.sql
--     instead of modifying existing tables destructively.
-- =====================================================================


-- =========================================
-- TABLE 1: CINEMA
-- =========================================
-- Stores authorized cinema manager accounts used for JWT authentication and
-- shared single-hall venue profile management.
--   - password stores a BCrypt hash (never plain text).
--   - email is normalized to lowercase and enforced unique.
--   - email_verified starts FALSE until the manager confirms via /verify-email.
--   - auth_version increments on password reset and server-side logout to revoke old JWTs.

CREATE TABLE IF NOT EXISTS cinema (
    id BIGSERIAL PRIMARY KEY,

    name VARCHAR(100) NOT NULL,

    address VARCHAR(200),

    email VARCHAR(100) NOT NULL UNIQUE,

    password VARCHAR(100) NOT NULL,

    email_verified BOOLEAN NOT NULL DEFAULT FALSE,

    auth_version BIGINT NOT NULL DEFAULT 0
);


-- =========================================
-- TABLE 2: AUTH_CHALLENGE
-- =========================================
-- Stores single-use authentication challenges for email verification,
-- password resets, and Step 2 login OTP verification.
--   - Raw secrets/OTPs are NEVER stored; secret_digest holds an HMAC-SHA256 hex digest.
--   - auth_version binds each challenge to the manager's current session version.
--   - consumed_at records single-use redemption or invalidation timestamp.
--   - failed_attempts tracks wrong OTP/token tries (blocked at 5 attempts).

CREATE TABLE IF NOT EXISTS auth_challenge (
    id UUID PRIMARY KEY,

    cinema_id BIGINT NOT NULL REFERENCES cinema(id) ON DELETE CASCADE,

    purpose VARCHAR(30) NOT NULL,

    target_email VARCHAR(100) NOT NULL,

    secret_digest VARCHAR(64) NOT NULL,

    auth_version BIGINT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    expires_at TIMESTAMPTZ NOT NULL,

    consumed_at TIMESTAMPTZ,

    failed_attempts INTEGER NOT NULL DEFAULT 0,

    CHECK (purpose IN ('VERIFY_EMAIL', 'RESET_PASSWORD', 'LOGIN_OTP')),

    CHECK (failed_attempts >= 0),

    CHECK (expires_at > created_at)
);

CREATE INDEX IF NOT EXISTS idx_auth_challenge_cinema_purpose
    ON auth_challenge(cinema_id, purpose);

CREATE INDEX IF NOT EXISTS idx_auth_challenge_expiration
    ON auth_challenge(expires_at);

CREATE INDEX IF NOT EXISTS idx_auth_challenge_consumed_at
    ON auth_challenge(consumed_at);


-- =========================================
-- TABLE 3: MOVIE
-- =========================================
-- Stores the cinema's movie catalog. duration_minutes must be positive because ShowtimeService
-- adds it to show_time to calculate screening end times and hall overlap intervals.

CREATE TABLE IF NOT EXISTS movie (
    id BIGSERIAL PRIMARY KEY,

    title VARCHAR(150) NOT NULL,

    description VARCHAR(500),

    duration_minutes INT NOT NULL CHECK (duration_minutes > 0),

    archived BOOLEAN NOT NULL DEFAULT FALSE,

    archived_at TIMESTAMP
);


-- =========================================
-- TABLE 4: MOVIE_IMAGE
-- =========================================
-- Stores binary poster images (BYTEA) in a separate 1-to-1 table keyed by movie_id
-- so movie catalog queries do not pull large binary blobs unless a poster is requested.

CREATE TABLE IF NOT EXISTS movie_image (
    movie_id BIGINT PRIMARY KEY REFERENCES movie(id),

    content_type VARCHAR(50) NOT NULL,

    data BYTEA NOT NULL,

    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);


-- =========================================
-- TABLE 5: SHOWTIME
-- =========================================
-- Stores scheduled screenings in the cinema's single hall.
-- uq_showtime_date_time blocks duplicate start slots at the DB level; ShowtimeService
-- additionally checks full [start, end) duration overlaps across screenings.

CREATE TABLE IF NOT EXISTS showtime (
    id BIGSERIAL PRIMARY KEY,

    movie_id BIGINT NOT NULL REFERENCES movie(id),

    show_date DATE NOT NULL,

    show_time TIME NOT NULL,

    price NUMERIC(10,2) NOT NULL,

    total_seats INT NOT NULL CHECK (total_seats > 0),

    seats_per_row INT NOT NULL CHECK (seats_per_row > 0),

    active BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT uq_showtime_date_time UNIQUE (show_date, show_time)
);


-- =========================================
-- TABLE 6: RESERVATION
-- =========================================
-- Stores customer reservations linked to a showtime (populated by the reservation workflow
-- and queried read-only by ShowtimeRepository to protect booked showtimes from conflicting edits).
-- Only CONFIRMED and PAID reservations occupy seats or restrict showtime updates.

CREATE TABLE IF NOT EXISTS reservation (
    id VARCHAR(36) PRIMARY KEY,
    showtime_id BIGINT NOT NULL REFERENCES showtime(id),
    customer_id BIGINT NOT NULL,
    customer_name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL
        CONSTRAINT chk_reservation_status
        CHECK (status IN ('CONFIRMED', 'REJECTED', 'PAID', 'CANCELLED')),
    reason VARCHAR(200),
    total_amount NUMERIC(10,2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    cancelled_at TIMESTAMP
);


-- =========================================
-- TABLE 7: RESERVATION_SEAT
-- =========================================
-- Maps individual seat numbers (1..total_seats) reserved under each reservation.
-- Composite PK prevents duplicate seat entries per reservation, while uq_showtime_seat
-- prevents double-booking the same seat number for the same showtime.
-- Cancelled reservations delete rows here (releasing uq_showtime_seat) and copy them
-- to reservation_seat_history for audit visibility.

CREATE TABLE IF NOT EXISTS reservation_seat (
    reservation_id VARCHAR(36) NOT NULL REFERENCES reservation(id),
    showtime_id BIGINT NOT NULL REFERENCES showtime(id),
    seat_number INT NOT NULL CHECK (seat_number > 0),

    PRIMARY KEY (reservation_id, seat_number),

    CONSTRAINT uq_showtime_seat
        UNIQUE (showtime_id, seat_number)
);


-- =========================================
-- TABLE 8: RESERVATION_SEAT_HISTORY
-- =========================================
-- Preserves original seat allocations for CANCELLED reservations after active
-- reservation_seat rows are deleted to release uq_showtime_seat.

CREATE TABLE IF NOT EXISTS reservation_seat_history (
    reservation_id VARCHAR(36) NOT NULL REFERENCES reservation(id),
    showtime_id BIGINT NOT NULL,
    seat_number INT NOT NULL CHECK (seat_number > 0),
    released_at TIMESTAMP NOT NULL DEFAULT NOW(),

    PRIMARY KEY (reservation_id, seat_number)
);


-- =========================================
-- TABLE 9: RESERVATION_ARCHIVE
-- =========================================
-- Immutable snapshot table preserving payment/cancellation history before
-- permanently deleting eligible completed showtimes or purging expired movies.

CREATE TABLE IF NOT EXISTS reservation_archive (
    reservation_id VARCHAR(36) PRIMARY KEY,
    showtime_id BIGINT NOT NULL,
    movie_id BIGINT NOT NULL,
    movie_title VARCHAR(150) NOT NULL,
    show_date DATE NOT NULL,
    show_time TIME NOT NULL,
    customer_id BIGINT,
    customer_name VARCHAR(100),
    seat_numbers VARCHAR(500) NOT NULL DEFAULT '',
    total_amount NUMERIC(10,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reason VARCHAR(200),
    original_created_at TIMESTAMP NOT NULL,
    cancelled_at TIMESTAMP,
    archived_at TIMESTAMP NOT NULL DEFAULT NOW()
);
