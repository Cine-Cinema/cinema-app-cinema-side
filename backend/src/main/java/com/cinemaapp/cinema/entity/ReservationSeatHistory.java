package com.cinemaapp.cinema.entity;

import com.cinemaapp.cinema.config.TimeConfig;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * අවලංගු කළ ({@code CANCELLED}) reservation එකක පෙර වෙන් කර තිබූ ආසන ඉතිහාසය රඳවා ගන්නා
 * JPA Entity එකයි ({@code reservation_seat_history} වගුව).
 *
 * <p>{@code reservation_seat} වගුවේ {@code uq_showtime_seat (showtime_id, seat_number)}
 * constraint එක නිසා, reservation එකක් අවලංගු කළ විට {@code reservation_seat} පේළි
 * මැකීමට සිදු වේ (එවිට වෙනත් customer කෙනෙකුට එම ආසන නැවත වෙන් කළ හැක).
 * එසේ මකා දැමීමට පෙර මුල් ආසන අංක මෙම වගුවේ සුරැකීමෙන් Manager හට හා audit වාර්තා වලට
 * අවලංගු කළ ආසන ඉතිහාසය තවදුරටත් පෙනේ.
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
