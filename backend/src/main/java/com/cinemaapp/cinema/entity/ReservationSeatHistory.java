package com.cinemaapp.cinema.entity;

import com.cinemaapp.cinema.config.TimeConfig;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * JPA entity that keeps the seat history of a {@code CANCELLED} reservation
 * in the {@code reservation_seat_history} table.
 *
 * <p>Because of the {@code uq_showtime_seat (showtime_id, seat_number)} constraint on
 * {@code reservation_seat}, those rows must be deleted on cancellation so another customer
 * can book the seats. Saving the original seat numbers here lets managers and audit reports
 * still see the cancelled seats.
 */
@Entity
@Table(name = "reservation_seat_history")
public class ReservationSeatHistory {

    @EmbeddedId
    private ReservationSeatId id;

    @Column(name = "showtime_id", nullable = false)
    private Long showtimeId;

    @Column(name = "released_at", nullable = false)
    private LocalDateTime releasedAt;

    public ReservationSeatHistory() {
    }

    public ReservationSeatHistory(
            String reservationId,
            Long showtimeId,
            Integer seatNumber,
            LocalDateTime releasedAt
    ) {
        this.id = new ReservationSeatId(reservationId, seatNumber);
        this.showtimeId = showtimeId;
        this.releasedAt = releasedAt;
    }

    @PrePersist
    public void onCreate() {
        if (releasedAt == null) {
            releasedAt = LocalDateTime.now(TimeConfig.CINEMA_TIME_ZONE);
        }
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

    public LocalDateTime getReleasedAt() {
        return releasedAt;
    }
}
