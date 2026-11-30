package com.cinemaapp.cinema.dto;

import com.cinemaapp.cinema.enums.ReservationStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Reservation cancellation මෙහෙයුමක ප්‍රතිඵලය නිරූපණය කරන DTO එකයි.
 *
 * <p>වැදගත්: {@code outcome} මඟින් අවලංගු කිරීම පිළිගත්තාද ({@code ACCEPTED}) නැතහොත්
 * ප්‍රතික්ෂේප කළාද ({@code REJECTED}) යන්න පෙන්වන අතර, {@code status} මඟින් Cinema DB හි
 * වර්තමාන authoritative booking තත්ත්වය (උදා: {@code CANCELLED}, හෝ ගෙවා තිබුණි නම්
 * {@code PAID}) නිවැරදිව දක්වයි. එමඟින් පෙර confirmed booking එකක් cancel කිරීමට ගොස්
 * reject වූ විට {@code REJECTED} ලෙස වරදවා වටහා ගැනීම වළකී.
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
