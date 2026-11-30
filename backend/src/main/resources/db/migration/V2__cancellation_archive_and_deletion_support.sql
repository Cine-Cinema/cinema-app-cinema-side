-- =====================================================================
-- V2 SAFE NON-DESTRUCTIVE MIGRATION
-- Supports:
--   Feature 3: Reservation Cancellation (CANCELLED status + seat history)
--   Feature 4: Movie Archiving (archived + archived_at)
--   Feature 5: Historical Payment/Booking Preservation (reservation_archive)
--
-- IMPORTANT: Take a pg_dump backup before executing against an active DB:
--   pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -F c -f cinema_backup_before_v2.dump
-- =====================================================================

BEGIN;

-- 1. Safely replace the reservation.status CHECK constraint to allow CANCELLED
--    without deleting or modifying existing rows.
DO $$
DECLARE
    constraint_name_var text;
BEGIN
    SELECT conname INTO constraint_name_var
    FROM pg_constraint
    WHERE conrelid = 'reservation'::regclass
      AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%status%';

    IF constraint_name_var IS NOT NULL THEN
        EXECUTE format('ALTER TABLE reservation DROP CONSTRAINT %I', constraint_name_var);
    END IF;
END $$;

ALTER TABLE reservation
    ADD CONSTRAINT chk_reservation_status
    CHECK (status IN ('CONFIRMED', 'REJECTED', 'PAID', 'CANCELLED'));

-- 2. Add cancellation timestamp column on reservation
ALTER TABLE reservation
    ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP;

-- 3. Create reservation_seat_history so cancelling a reservation can delete
--    rows from reservation_seat (releasing uq_showtime_seat) while preserving
--    which seats were originally booked.
CREATE TABLE IF NOT EXISTS reservation_seat_history (
    reservation_id VARCHAR(36) NOT NULL REFERENCES reservation(id),
    showtime_id BIGINT NOT NULL,
    seat_number INT NOT NULL CHECK (seat_number > 0),
    released_at TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (reservation_id, seat_number)
);

-- 4. Add movie archiving columns (default FALSE preserves all existing movies)
ALTER TABLE movie
    ADD COLUMN IF NOT EXISTS archived BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE movie
    ADD COLUMN IF NOT EXISTS archived_at TIMESTAMP;

-- 5. Create reservation_archive to retain PAID/CANCELLED/REJECTED audit & payment
--    history before permanently deleting eligible completed showtimes or purged movies.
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

COMMIT;
