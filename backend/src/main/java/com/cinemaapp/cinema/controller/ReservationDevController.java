package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.dto.CancelReservationRequest;
import com.cinemaapp.cinema.dto.ReservationCancellationResult;
import com.cinemaapp.cinema.dto.ReservationRequest;
import com.cinemaapp.cinema.dto.ReservationResultResponse;
import com.cinemaapp.cinema.service.ReservationCancellationService;
import com.cinemaapp.cinema.service.ReservationService;

import jakarta.validation.Valid;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Development-only ({@code @Profile("dev")}) REST controller for testing
 * reservation processing and customer cancellation locally, with or without Kafka.
 *
 * <p>Disabled unless the "dev" profile is active; requires a valid Cinema Manager JWT.
 * In production, Fan customers never call this endpoint directly (requests come through Kafka).
 */
@Profile("dev")
@RestController
@RequestMapping("/api/dev/reservations")
public class ReservationDevController {

    private final ReservationService reservationService;
    private final ReservationCancellationService reservationCancellationService;

    public ReservationDevController(
            ReservationService reservationService,
            ReservationCancellationService reservationCancellationService
    ) {
        this.reservationService = reservationService;
        this.reservationCancellationService = reservationCancellationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResultResponse> processReservation(
            @Valid @RequestBody ReservationRequest request
    ) {

        ReservationResultResponse response =
                reservationService.processReservation(request);

        return ResponseEntity.ok(response);
    }

    /**
     * Used in dev testing to directly test Fan customer cancellation logic
     * (owner check and seat release).
     */
    @PostMapping("/{reservationId}/cancel")
    public ResponseEntity<ReservationCancellationResult> cancelCustomerReservation(
            @PathVariable String reservationId,
            @Valid @RequestBody CancelReservationRequest request
    ) {
        if (request == null || request.getCustomerId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Customer ID is required for customer cancellation"
            );
        }
        ReservationCancellationResult result =
                reservationCancellationService.cancelCustomerReservation(
                        reservationId,
                        request.getCustomerId(),
                        request.getReason()
                );
        return ResponseEntity.ok(result);
    }
}