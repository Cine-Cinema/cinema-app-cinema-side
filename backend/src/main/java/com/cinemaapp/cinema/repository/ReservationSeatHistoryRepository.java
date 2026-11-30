package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.ReservationSeatHistory;
import com.cinemaapp.cinema.entity.ReservationSeatId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * අවලංගු කළ reservations වල මුල් ආසන ඉතිහාසය ({@code reservation_seat_history})
 * කියවීමට සහ කළමනාකරණය කිරීමට භාවිතා කරන Spring Data JPA Repository interface එකයි.
 */
public interface ReservationSeatHistoryRepository
        extends JpaRepository<ReservationSeatHistory, ReservationSeatId> {

    List<ReservationSeatHistory> findById_ReservationIdOrderById_SeatNumberAsc(
            String reservationId
    );

    List<ReservationSeatHistory> findById_ReservationIdInOrderById_SeatNumberAsc(
            Collection<String> reservationIds
    );

    @Modifying
    @Query("DELETE FROM ReservationSeatHistory h WHERE h.showtimeId = :showtimeId")
    void deleteByShowtimeId(@Param("showtimeId") Long showtimeId);
}
