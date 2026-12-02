package com.cinemaapp.cinema.dto;

import com.cinemaapp.cinema.enums.ReservationStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO that holds the result of cancelling a reservation.
 *
 * <p>Important: {@code outcome} shows whether the cancellation was accepted ({@code ACCEPTED})
 * or rejected ({@code REJECTED}), while {@code status} shows the real booking status in the
 * Cinema database (such as {@code CANCELLED}, or {@code PAID} if it was already paid).
 * This keeps a rejected cancel request on a paid booking from being misread as a {@code REJECTED} booking.
 */
public class ReservationCancellationResult {

    private final String reservationId;
    private final String action;
    private final String outcome;
    private final ReservationStatus status;
    private final String reason;
    private final List<Integer> releasedSeats;
    private final LocalDateTime cancelledAt;

    public ReservationCancellationResult(
            String reservationId,
            String outcome,
            ReservationStatus status,
            String reason,
            List<Integer> releasedSeats,
            LocalDateTime cancelledAt
    ) {
        this.reservationId = reservationId;
        this.action = "CANCEL";
        this.outcome = outcome;
        this.status = status;
        this.reason = reason;
        this.releasedSeats = releasedSeats == null ? List.of() : List.copyOf(releasedSeats);
        this.cancelledAt = cancelledAt;
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getAction() {
        return action;
    }

    public String getOutcome() {
        return outcome;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public List<Integer> getReleasedSeats() {
        return releasedSeats;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }
}
