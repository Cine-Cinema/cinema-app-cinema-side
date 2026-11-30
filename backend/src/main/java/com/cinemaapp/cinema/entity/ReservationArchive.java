package com.cinemaapp.cinema.entity;

import com.cinemaapp.cinema.config.TimeConfig;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * අවසන් වූ showtime හෝ purge කළ movie එකක් ස්ථිරව මකා දැමීමට පෙර, එහි {@code PAID},
 * {@code CANCELLED}, හෝ {@code REJECTED} reservation සහ ගෙවීම් ඉතිහාසය ස්ථිරව ආරක්ෂා
 * කර තබන {@code reservation_archive} snapshot Entity එකයි.
 *
 * <p>{@code showtime} හෝ {@code movie} rows delete කළද customer ගෙවීම් ඉතිහාසය අහිමි නොවීමට
 * මෙහි foreign keys නොමැතිව denormalized snapshot එකක් ලෙස දත්ත ගබඩා කෙරේ.
 */
@Entity
@Table(name = "reservation_archive")
public class ReservationArchive {

    @Id
    @Column(name = "reservation_id", nullable = false, length = 36)
    private String reservationId;

    @Column(name = "showtime_id", nullable = false)
    private Long showtimeId;

    @Column(name = "movie_id", nullable = false)
    private Long movieId;

    @Column(name = "movie_title", nullable = false, length = 150)
    private String movieTitle;

    @Column(name = "show_date", nullable = false)
    private LocalDate showDate;

    @Column(name = "show_time", nullable = false)
    private LocalTime showTime;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "customer_name", length = 100)
    private String customerName;

    @Column(name = "seat_numbers", nullable = false, length = 500)
    private String seatNumbers;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "reason", length = 200)
    private String reason;

    @Column(name = "original_created_at", nullable = false)
    private LocalDateTime originalCreatedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "archived_at", nullable = false)
    private LocalDateTime archivedAt;

    public ReservationArchive() {
    }

    public ReservationArchive(
            String reservationId,
            Long showtimeId,
            Long movieId,
            String movieTitle,
            LocalDate showDate,
            LocalTime showTime,
            Long customerId,
            String customerName,
            String seatNumbers,
            BigDecimal totalAmount,
            String status,
            String reason,
            LocalDateTime originalCreatedAt,
            LocalDateTime cancelledAt,
            LocalDateTime archivedAt
    ) {
        this.reservationId = reservationId;
        this.showtimeId = showtimeId;
        this.movieId = movieId;
        this.movieTitle = movieTitle;
        this.showDate = showDate;
        this.showTime = showTime;
        this.customerId = customerId;
        this.customerName = customerName;
        this.seatNumbers = seatNumbers == null ? "" : seatNumbers;
        this.totalAmount = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        this.status = status;
        this.reason = reason;
        this.originalCreatedAt = originalCreatedAt;
        this.cancelledAt = cancelledAt;
        this.archivedAt = archivedAt;
    }

    @PrePersist
    public void onCreate() {
        if (archivedAt == null) {
            archivedAt = LocalDateTime.now(TimeConfig.CINEMA_TIME_ZONE);
        }
    }

    public String getReservationId() {
        return reservationId;
    }

    public Long getShowtimeId() {
        return showtimeId;
    }

    public Long getMovieId() {
        return movieId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public LocalDate getShowDate() {
        return showDate;
    }

    public LocalTime getShowTime() {
        return showTime;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getSeatNumbers() {
        return seatNumbers;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getOriginalCreatedAt() {
        return originalCreatedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public LocalDateTime getArchivedAt() {
        return archivedAt;
    }
}
