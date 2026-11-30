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

    /** Legacy MVC tests සඳහා backward-compatible constructor. */
    public ReservationController(
            ManagerReservationService managerReservationService
    ) {
        this(managerReservationService, null);
    }

    @Autowired
    public ReservationController(
            ManagerReservationService managerReservationService,
            ReservationCancellationService reservationCancellationService
    ) {
        this.managerReservationService = managerReservationService;
        this.reservationCancellationService = reservationCancellationService;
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
     * ගෙවා නොමැති ({@code CONFIRMED}) booking එකක් Cinema Manager විසින් අවලංගු කර
     * ආසන නිදහස් කරයි (idempotent if already {@code CANCELLED}; {@code PAID} හෝ {@code REJECTED} 409 ලෙස block වේ).
     *
     * @param reservationId booking UUID string එක
     * @param request       විකල්ප cancellation හේතුව
     * @return යාවත්කාලීන වූ {@link ManagerReservationResponse}
     */
    @PostMapping("/{reservationId}/cancel")
    public ResponseEntity<ManagerReservationResponse> cancelReservation(
            @PathVariable String reservationId,
            @Valid @RequestBody(required = false) CancelReservationRequest request
    ) {
        String reason = request != null ? request.getReason() : null;
        reservationCancellationService.cancelByManager(reservationId, reason);
        return ResponseEntity.ok(
                managerReservationService.getReservation(reservationId)
        );
    }

    /**
     * ස්ථිරව මකා දැමූ showtimes/movies වල ආරක්ෂිත ගෙවීම් හා booking ඉතිහාසය ලබා දෙයි.
     */
    @GetMapping("/archive")
    public ResponseEntity<List<ReservationArchive>> listArchivedReservations() {
        return ResponseEntity.ok(
                managerReservationService.listArchivedReservations()
        );
    }
}
