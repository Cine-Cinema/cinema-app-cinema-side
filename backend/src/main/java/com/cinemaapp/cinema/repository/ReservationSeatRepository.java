package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.ReservationSeat;
import com.cinemaapp.cinema.entity.ReservationSeatId;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * Provides database operations for seats assigned to reservations.
 *
 * The entity uses a composite primary key represented by
 * ReservationSeatId.
 */
public interface ReservationSeatRepository
        extends JpaRepository<ReservationSeat, ReservationSeatId> {

    /**
     * Retrieves seat records for a particular showtime.
     *
     * This returns records without filtering reservation status.
     * Status-aware availability calculations must use the
     * appropriate reservation-status filter.
     */
    List<ReservationSeat> findByShowtimeId(
            Long showtimeId
    );

    /**
     * Retrieves all seat records belonging to one reservation.
     *
     * The underscore explicitly indicates traversal into
     * the embedded ID's reservationId property.
     */
    List<ReservationSeat> findById_ReservationId(
            String reservationId
    );

    /**
     * Batch-loads seat records for a set of reservation IDs sorted by seat number
     * so listing reservations avoids per-row N+1 database queries.
     */
    List<ReservationSeat> findById_ReservationIdInOrderById_SeatNumberAsc(
            Collection<String> reservationIds
    );

    /**
     * Reservation එකක් අවලංගු කරන විට {@code uq_showtime_seat} constraint එක නිදහස් කිරීම සඳහා
     * එම reservation එකට අදාළ සියලුම active {@code reservation_seat} පේළි මකා දමයි.
     */
    @Modifying
    @Query("DELETE FROM ReservationSeat rs WHERE rs.id.reservationId = :reservationId")
    void deleteByReservationId(@Param("reservationId") String reservationId);

    /**
     * සම්පූර්ණ වූ showtime එකක් ස්ථිරව මකා දැමීමට පෙර ඊට අදාළ child seat records ඉවත් කරයි.
     */
    @Modifying
    @Query("DELETE FROM ReservationSeat rs WHERE rs.showtimeId = :showtimeId")
    void deleteByShowtimeId(@Param("showtimeId") Long showtimeId);
}