package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.Showtime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

import java.time.LocalDate;
import java.util.List;

/**
 * Spring Data JPA repository for {@link Showtime}.
 *
 * <p>Includes derived queries to list showtimes, native PostgreSQL queries to check
 * {@code reservation} and {@code reservation_seat} tables, and a pessimistic write lock
 * method to prevent conflicting updates at the same time.
 */
public interface ShowtimeRepository
        extends JpaRepository<Showtime, Long> {

    /**
     * Gets all showtimes on a given date, sorted by start time.
     *
     * @param showDate date to check
     * @return list of showtimes ordered by {@code show_time}
     */
    List<Showtime> findByShowDateOrderByShowTimeAsc(
            LocalDate showDate
    );

    /**
     * Gets all showtimes for one movie, sorted by date and time.
     *
     * @param movieId ID of the movie
     * @return list of showtimes ordered by {@code show_date} and {@code show_time}
     */
    List<Showtime> findByMovieIdOrderByShowDateAscShowTimeAsc(
            Long movieId
    );

    /**
     * Gets showtimes for one movie on a specific date, sorted by start time.
     *
     * @param movieId  movie ID
     * @param showDate screening date
     * @return list of showtimes ordered by {@code show_time}
     */
    List<Showtime> findByMovieIdAndShowDateOrderByShowTimeAsc(
            Long movieId,
            LocalDate showDate
    );

    /**
     * Counts active/committed bookings ({@code CONFIRMED} or {@code PAID}) for a showtime
     * using native SQL.
     *
     * <p>Ignores {@code REJECTED} and {@code CANCELLED} bookings. Used by {@code ShowtimeService}
     * to block changes to movie, schedule, or row layout when customers hold active tickets
     * (ticket price can still be changed separately via {@code updateShowtimePrice}).
     *
     * @param showtimeId showtime ID to check
     * @return number of {@code CONFIRMED} or {@code PAID} reservations
     */
    @Query(
            value = """
                SELECT COUNT(*)
                FROM reservation
                WHERE showtime_id = :showtimeId
                  AND status IN ('CONFIRMED', 'PAID')
                """,
            nativeQuery = true
    )
    long countCommittedReservations(
            @Param("showtimeId") Long showtimeId
    );

    /**
     * Finds the highest seat number currently booked in a {@code CONFIRMED} or {@code PAID}
     * reservation for a showtime.
     *
     * <p>Joins active {@code reservation_seat} rows with {@code reservation} and returns {@code 0}
     * via {@code COALESCE(..., 0)} if there are no bookings. Used to prevent reducing
     * {@code totalSeats} below a seat that is already booked.
     *
     * @param showtimeId showtime ID
     * @return highest booked seat number, or {@code 0} if none
     */
    @Query(
            value = """
                SELECT COALESCE(MAX(rs.seat_number), 0)
                FROM reservation_seat rs
                JOIN reservation r
                    ON r.id = rs.reservation_id
                WHERE rs.showtime_id = :showtimeId
                  AND r.status IN ('CONFIRMED', 'PAID')
                """,
            nativeQuery = true
    )
    int findHighestReservedSeat(
            @Param("showtimeId") Long showtimeId
    );

    /**
     * Gets all seat numbers currently booked as {@code CONFIRMED} or {@code PAID}
     * for a showtime, sorted in ascending order.
     *
     * <p>Joins {@code reservation_seat} and {@code reservation} while skipping
     * {@code REJECTED} and {@code CANCELLED} rows, to show occupied seats in the seat map
     * and Kafka catalog snapshot.
     *
     * @param showtimeId showtime ID
     * @return sorted list of booked seat numbers (ascending)
     */
    @Query(
            value = """
                SELECT rs.seat_number
                FROM reservation_seat rs
                JOIN reservation r
                    ON r.id = rs.reservation_id
                WHERE rs.showtime_id = :showtimeId
                  AND r.showtime_id = :showtimeId
                  AND r.status IN ('CONFIRMED', 'PAID')
                ORDER BY rs.seat_number ASC
                """,
            nativeQuery = true
    )
    List<Integer> findReservedSeatNumbers(
            @Param("showtimeId") Long showtimeId
    );

    /**
     * Gets all showtimes currently marked as {@code active = true}.
     *
     * <p>Used by {@code ShowtimeLifecycleService} when turning off expired showtimes
     * so already inactive rows are not updated again.
     *
     * @return currently active showtime rows
     */
    List<Showtime> findByActiveTrue();

    /**
     * Loads a Showtime row with a database write lock ({@code SELECT ... FOR UPDATE}).
     *
     * <p>Makes simultaneous seat bookings, price updates, or cancellations run one after another
     * for the same showtime so race conditions and deadlocks do not happen.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Showtime s WHERE s.id = :showtimeId")
    Optional<Showtime> findByIdForUpdate(
            @Param("showtimeId") Long showtimeId
    );

    /**
     * Serializes cinema hall scheduling changes until
     * the current database transaction finishes.
     */
    @Query(
            value = """
                SELECT 1
                FROM pg_advisory_xact_lock(824601)
                """,
            nativeQuery = true
    )
    int acquireScheduleLock();

}