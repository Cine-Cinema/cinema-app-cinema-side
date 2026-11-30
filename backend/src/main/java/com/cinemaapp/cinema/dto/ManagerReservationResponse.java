package com.cinemaapp.cinema.dto;

import com.cinemaapp.cinema.enums.ReservationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only response DTO returned to authenticated cinema managers by {@code ReservationController}.
 *
 * <p>Exposes safe reservation fields without leaking raw JPA entities or lazy proxies.
 * {@code seatNumbers} is derived from {@code reservation_seat} in the Cinema database
 * (empty for {@code REJECTED} reservations).
 */
public class ManagerReservationResponse {

    private final String reservationId;
    private final Long showtimeId;
    private final String movieTitle;
    private final Long customerId;
    private final String customerName;
    private final List<Integer> seatNumbers;
    private final BigDecimal totalAmount;
    private final ReservationStatus status;
    private final String reason;
    private final LocalDateTime createdAt;
    private final LocalDateTime cancelledAt;

    /** Backward-compatible constructor. */
    public ManagerReservationResponse(
            String reservationId,
            Long showtimeId,
            String movieTitle,
            Long customerId,
            String customerName,
            List<Integer> seatNumbers,
            BigDecimal totalAmount,
            ReservationStatus status,
            String reason,
            LocalDateTime createdAt
    ) {
        this(
                reservationId,
                showtimeId,
                movieTitle,
                customerId,
                customerName,
                seatNumbers,
                totalAmount,
                status,
                reason,
                createdAt,
                null
        );
    }

    public ManagerReservationResponse(
            String reservationId,
            Long showtimeId,
            String movieTitle,
            Long customerId,
            String customerName,
            List<Integer> seatNumbers,
            BigDecimal totalAmount,
            ReservationStatus status,
            String reason,
            LocalDateTime createdAt,
            LocalDateTime cancelledAt
    ) {
        this.reservationId = reservationId;
        this.showtimeId = showtimeId;
        this.movieTitle = movieTitle;
        this.customerId = customerId;
        this.customerName = customerName;
        this.seatNumbers = seatNumbers == null ? List.of() : List.copyOf(seatNumbers);
        this.totalAmount = totalAmount;
        this.status = status;
        this.reason = reason;
        this.createdAt = createdAt;
        this.cancelledAt = cancelledAt;
    }

    public String getReservationId() {
        return reservationId;
    }

    public Long getShowtimeId() {
        return showtimeId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public List<Integer> getSeatNumbers() {
        return seatNumbers;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }
}
