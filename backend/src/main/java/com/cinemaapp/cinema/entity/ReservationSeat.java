package com.cinemaapp.cinema.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * {@code reservation_seat} වගුවේ වෙන් කළ තනි ආසනයක් නිරූපණය කරන JPA Entity එකයි.
 *
 * <p>PostgreSQL {@code uq_showtime_seat (showtime_id, seat_number)} constraint එක මඟින්
 * එකම showtime එකක එකම ආසනය දෙදෙනෙකුට book වීම DB මට්ටමින් වළක්වයි.
 * Booking අවලංගු කළ විට මෙහි පේළි මකා {@code ReservationSeatHistory} වෙත ගෙන යයි.
 */
@Entity
@Table(name = "reservation_seat")
public class ReservationSeat {

    /**
     * Composite primary key containing reservation ID
     * and seat number.
     */
    @EmbeddedId
    private ReservationSeatId id;

    /**
     * Identifies the showtime to which this seat belongs.
     */
    @Column(name = "showtime_id", nullable = false)
    private Long showtimeId;

    /**
     * Required by JPA.
     */
    public ReservationSeat() {
    }

    public ReservationSeat(
            String reservationId,
            Long showtimeId,
            Integer seatNumber
    ) {

        this.id = new ReservationSeatId(
                reservationId,
                seatNumber
        );

        this.showtimeId = showtimeId;
    }

    public ReservationSeatId getId() {
        return id;
    }

    public Long getShowtimeId() {
        return showtimeId;
    }

    public String getReservationId() {
        return id.getReservationId();
    }

    public Integer getSeatNumber() {
        return id.getSeatNumber();
    }
}