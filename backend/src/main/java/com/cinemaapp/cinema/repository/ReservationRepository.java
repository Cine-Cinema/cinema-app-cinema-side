package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.enums.ReservationStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

/**
 * Provides database operations for customer reservations.
 *
 * Spring Data JPA automatically implements standard CRUD methods
 * and generates queries from the method names below.
 */
public interface ReservationRepository
        extends JpaRepository<Reservation, String> {

    /**
     * Retrieves all reservations across all showtimes, newest first.
     */
    List<Reservation> findAllByOrderByCreatedAtDesc();

    /**
     * Retrieves all reservations with a given status, newest first.
     */
    List<Reservation> findByStatusOrderByCreatedAtDesc(
            ReservationStatus status
    );

    /**
     * Retrieves all reservations belonging to one showtime,
     * with the newest reservations first.
     */
    List<Reservation> findByShowtimeIdOrderByCreatedAtDesc(
            Long showtimeId
    );

    /**
     * Retrieves reservations matching both showtime ID and status, newest first.
     */
    List<Reservation> findByShowtimeIdAndStatusOrderByCreatedAtDesc(
            Long showtimeId,
            ReservationStatus status
    );

    /**
     * Counts reservations that have the given status.
     *
     * Example:
     * CONFIRMED = 12
     * PAID = 8
     */
    long countByStatus(ReservationStatus status);


    /**
     * Counts reservations created within the given time range.
     *
     * start inclusive.
     * end exclusive.
     */
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            LocalDateTime start,
            LocalDateTime end
    );


    /**
     * Counts reservations created within a time range that currently have the given status.
     */
    long countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            ReservationStatus status,
            LocalDateTime start,
            LocalDateTime end
    );


    /**
     * Counts reservations cancelled within the given time range.
     */
    long countByStatusAndCancelledAtGreaterThanEqualAndCancelledAtLessThan(
            ReservationStatus status,
            LocalDateTime start,
            LocalDateTime end
    );



    /**
     * Retrieves reservations for a particular showtime
     * having any of the specified statuses.
     */
    List<Reservation> findByShowtimeIdAndStatusIn(
            Long showtimeId,
            Collection<ReservationStatus> statuses
    );

    /**
     * Acquires a pessimistic write lock on a single reservation row so concurrent
     * manager payment updates cannot race with each other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r WHERE r.id = :reservationId")
    Optional<Reservation> findByIdForUpdate(
            @Param("reservationId") String reservationId
    );

    List<Reservation> findByShowtimeId(Long showtimeId);

    /**
     * Deletes original {@code reservation} rows for a finished showtime after copying its
     * history into {@code reservation_archive}.
     */
    @Modifying
    @Query("DELETE FROM Reservation r WHERE r.showtimeId = :showtimeId")
    void deleteByShowtimeId(@Param("showtimeId") Long showtimeId);
}