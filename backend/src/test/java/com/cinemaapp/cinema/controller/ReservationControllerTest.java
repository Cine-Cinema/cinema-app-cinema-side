package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.config.SecurityConfig;
import com.cinemaapp.cinema.dto.ManagerReservationResponse;
import com.cinemaapp.cinema.dto.ReservationCancellationResult;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.exception.ApiErrorResponseWriter;
import com.cinemaapp.cinema.exception.ResourceNotFoundException;
import com.cinemaapp.cinema.service.JwtService;
import com.cinemaapp.cinema.service.ManagerReservationService;
import com.cinemaapp.cinema.service.ReservationCancellationService;
import com.cinemaapp.cinema.kafka.ReservationResultProducer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
/**
 * Sliced MVC and security tests for {@link ReservationController}.
 *
 * <p>Imports {@link SecurityConfig} and {@link ApiErrorResponseWriter} so JWT
 * authentication (401 without token, 200 with valid manager JWT) is verified
 * alongside HTTP status mapping and JSON serialization.
 */
@WebMvcTest(ReservationController.class)
@Import({SecurityConfig.class, ApiErrorResponseWriter.class})
class ReservationControllerTest {

    private static final String VALID_ID = "550e8400-e29b-41d4-a716-446655440000";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ManagerReservationService managerReservationService;

    @MockitoBean
    private ReservationCancellationService reservationCancellationService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private ReservationResultProducer reservationResultProducer;

    @Test
    void listReservations_withoutJwt_returns401() throws Exception {
        mockMvc.perform(get("/api/reservations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    @Test
    void listReservations_withValidManagerJwt_returns200() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(managerReservationService.listReservations(null, null))
                .willReturn(List.of(new ManagerReservationResponse(
                        VALID_ID,
                        6L,
                        "Avengers: Endgame",
                        25L,
                        "John Silva",
                        List.of(1, 2),
                        new BigDecimal("3000.00"),
                        ReservationStatus.CONFIRMED,
                        null,
                        LocalDateTime.of(2026, 11, 27, 10, 0)
                )));

        mockMvc.perform(get("/api/reservations")
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reservationId").value(VALID_ID))
                .andExpect(jsonPath("$[0].movieTitle").value("Avengers: Endgame"))
                .andExpect(jsonPath("$[0].seatNumbers[0]").value(1))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
    }

    @Test
    void markAsPaid_withValidManagerJwt_returnsPaidDto() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(managerReservationService.markAsPaid(VALID_ID))
                .willReturn(new ManagerReservationResponse(
                        VALID_ID,
                        6L,
                        "Avengers: Endgame",
                        25L,
                        "John Silva",
                        List.of(1, 2),
                        new BigDecimal("3000.00"),
                        ReservationStatus.PAID,
                        null,
                        LocalDateTime.of(2026, 11, 27, 10, 0)
                ));

        mockMvc.perform(put("/api/reservations/{id}/paid", VALID_ID)
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId").value(VALID_ID))
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void markAsPaid_rejectedReservation_returns409() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(managerReservationService.markAsPaid(VALID_ID))
                .willThrow(new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Rejected reservations cannot be marked as paid"
                ));

        mockMvc.perform(put("/api/reservations/{id}/paid", VALID_ID)
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void markAsPaid_missingReservation_returns404() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(managerReservationService.markAsPaid(VALID_ID))
                .willThrow(new ResourceNotFoundException("Reservation not found with id: " + VALID_ID));

        mockMvc.perform(put("/api/reservations/{id}/paid", VALID_ID)
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listReservations_invalidStatusParam_returns400() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);

        mockMvc.perform(get("/api/reservations")
                        .param("status", "UNKNOWN_STATUS")
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void cancelReservation_withValidManagerJwt_returnsCancelledDto() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(reservationCancellationService.cancelByManager(VALID_ID, "Customer called"))
                .willReturn(new ReservationCancellationResult(
                        VALID_ID, "ACCEPTED", ReservationStatus.CANCELLED, "Customer called", List.of(1, 2),
                        LocalDateTime.of(2026, 11, 27, 10, 5)
                ));
        given(managerReservationService.getReservation(VALID_ID))
                .willReturn(new ManagerReservationResponse(
                        VALID_ID, 6L, "Avengers: Endgame", 25L, "John Silva",
                        List.of(1, 2), new BigDecimal("3000.00"), ReservationStatus.CANCELLED,
                        "Customer called", LocalDateTime.of(2026, 11, 27, 10, 0),
                        LocalDateTime.of(2026, 11, 27, 10, 5)
                ));

        mockMvc.perform(post("/api/reservations/{id}/cancel", VALID_ID)
                        .header("Authorization", "Bearer valid-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Customer called\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.seatNumbers[0]").value(1));

        verify(reservationResultProducer)
                .publishCancellationResult(
                        any(ReservationCancellationResult.class)
                );
    }
}
