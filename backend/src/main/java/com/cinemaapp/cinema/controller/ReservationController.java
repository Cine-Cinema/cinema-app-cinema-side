package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.dto.CancelReservationRequest;
import com.cinemaapp.cinema.dto.ManagerReservationResponse;
import com.cinemaapp.cinema.entity.ReservationArchive;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.service.ManagerReservationService;
import com.cinemaapp.cinema.service.ReservationCancellationService;
import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.cinemaapp.cinema.dto.ReservationCancellationResult;
import com.cinemaapp.cinema.kafka.ReservationResultProducer;

import java.util.List;

/**
 * Protected manager-only REST controller for viewing customer reservations,
 * recording in-person payments, cancelling unpaid bookings, and viewing archived history.
 *
 * <p>All endpoints under {@code /api/reservations} require a valid Cinema Manager
 * JWT via {@link com.cinemaapp.cinema.config.SecurityConfig}.
 */
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ManagerReservationService managerReservationService;
    private final ReservationCancellationService reservationCancellationService;
    private final ReservationResultProducer reservationResultProducer;

    /** Backward-compatible constructor for legacy MVC tests. */
    public ReservationController(
            ManagerReservationService managerReservationService
    ) {
        this(managerReservationService, null, null);
    }

    @Autowired
    public ReservationController(
            ManagerReservationService managerReservationService,
            ReservationCancellationService reservationCancellationService,
            ReservationResultProducer reservationResultProducer
    ) {
        this.managerReservationService = managerReservationService;
        this.reservationCancellationService = reservationCancellationService;
        this.reservationResultProducer = reservationResultProducer;
    }

    /**
     * Lists reservations newest-first with optional showtime and status filters.
     *
     * @param showtimeId optional positive showtime ID filter
     * @param status     optional reservation status filter ({@code CONFIRMED}, {@code PAID}, {@code REJECTED})
     * @return HTTP 200 OK with list of {@link ManagerReservationResponse}
     */
    @GetMapping
    public ResponseEntity<List<ManagerReservationResponse>> listReservations(
            @RequestParam(required = false) Long showtimeId,
            @RequestParam(required = false) ReservationStatus status
    ) {
        return ResponseEntity.ok(
                managerReservationService.listReservations(showtimeId, status)
        );
    }

    /**
     * Retrieves one reservation by UUID.
     *
     * @param reservationId UUID string identifying the reservation
     * @return HTTP 200 OK with {@link ManagerReservationResponse}
     */
    @GetMapping("/{reservationId}")
    public ResponseEntity<ManagerReservationResponse> getReservation(
            @PathVariable String reservationId
    ) {
        return ResponseEntity.ok(
                managerReservationService.getReservation(reservationId)
        );
    }

    /**
     * Marks a {@code CONFIRMED} reservation as {@code PAID} (idempotent if already {@code PAID}).
     *
     * @param reservationId UUID string identifying the reservation
     * @return HTTP 200 OK with the updated {@link ManagerReservationResponse}
     */
    @PutMapping("/{reservationId}/paid")
    public ResponseEntity<ManagerReservationResponse> markReservationAsPaid(
            @PathVariable String reservationId
    ) {
        return ResponseEntity.ok(
                managerReservationService.markAsPaid(reservationId)
        );
    }

    /**
     * Lets the Cinema Manager cancel an unpaid ({@code CONFIRMED}) booking and free its seats
     * (safe to repeat if already {@code CANCELLED}; {@code PAID} or {@code REJECTED} fails with 409).
     *
     * @param reservationId booking UUID string
     * @param request       optional cancellation reason
     * @return updated {@link ManagerReservationResponse}
     */
    @PostMapping("/{reservationId}/cancel")
    public ResponseEntity<ManagerReservationResponse> cancelReservation(
            @PathVariable String reservationId,
            @Valid @RequestBody(required = false)
            CancelReservationRequest request
    ) {
        String reason = request != null
                ? request.getReason()
                : null;

        // 1. Cancel reservation and release seats.
        ReservationCancellationResult result =
                reservationCancellationService.cancelByManager(
                        reservationId,
                        reason
                );

        // 2. Send cancellation result to Fan backend.
        reservationResultProducer.publishCancellationResult(result);

        // 3. Return updated reservation to Cinema frontend.
        return ResponseEntity.ok(
                managerReservationService.getReservation(reservationId)
        );
    }

    /**
     * Returns saved payment and booking history for permanently deleted showtimes or movies.
     */
    @GetMapping("/archive")
    public ResponseEntity<List<ReservationArchive>> listArchivedReservations() {
        return ResponseEntity.ok(
                managerReservationService.listArchivedReservations()
        );
    }


}
