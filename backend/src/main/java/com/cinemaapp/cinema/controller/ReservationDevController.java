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
 * Kafka integration සමඟ හෝ ඊට පෙර reservation සැකසීම සහ customer cancellation
 * දේශීයව පරීක්ෂා කිරීමට ඇති Development-පමණක් ({@code @Profile("dev")}) REST controller එකයි.
 *
 * <p>Active "dev" profile නොමැති නම් අක්‍රිය වේ; authenticated Cinema Manager JWT එකක් අවශ්‍ය වේ.
 * සැබෑ නිෂ්පාදන ගමනේදී Fan පාරිභෝගිකයන් මෙම endpoint කෙලින්ම call නොකරයි (Kafka හරහා එයි).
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
     * Dev පරීක්ෂණ සඳහා Fan customer cancellation logic (ownership validation + seat release)
     * කෙළින්ම පරීක්ෂා කිරීමට භාවිතා කරයි.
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