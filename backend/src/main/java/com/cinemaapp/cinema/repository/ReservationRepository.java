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
    );/**
     * නිශ්චිත status එකක තිබෙන reservation ගණන ලබාගනී.
     *
     * උදාහරණ:
     * CONFIRMED = 12
     * PAID = 8
     */
    long countByStatus(ReservationStatus status);


    /**
     * ලබාදුන් කාල පරාසය තුළ create වූ
     * reservations ගණන ලබාගනී.
     *
     * start inclusive.
     * end exclusive.
     */
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            LocalDateTime start,
            LocalDateTime end
    );


    /**
     * කාල පරාසයක් තුළ create වූ reservations අතර
     * නිශ්චිත current status එකක ඇති ගණන ලබාගනී.
     */
    long countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            ReservationStatus status,
            LocalDateTime start,
            LocalDateTime end
    );


    /**
     * නිශ්චිත කාල පරාසයකදී cancel වූ
     * reservations ගණන ලබාගනී.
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
     * සම්පූර්ණ වූ showtime එකක history {@code reservation_archive} වෙත copy කළ පසු,
     * source {@code reservation} rows මකා දමයි.
     */
    @Modifying
    @Query("DELETE FROM Reservation r WHERE r.showtimeId = :showtimeId")
    void deleteByShowtimeId(@Param("showtimeId") Long showtimeId);
}