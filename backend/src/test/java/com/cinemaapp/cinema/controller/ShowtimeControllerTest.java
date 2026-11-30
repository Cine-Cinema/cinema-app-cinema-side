package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.config.SecurityConfig;
import com.cinemaapp.cinema.dto.ShowtimeResponse;
import com.cinemaapp.cinema.enums.ShowtimeLifecycleStatus;
import com.cinemaapp.cinema.exception.ApiErrorResponseWriter;
import com.cinemaapp.cinema.service.CatalogCleanupService;
import com.cinemaapp.cinema.service.JwtService;
import com.cinemaapp.cinema.service.ShowtimeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sliced MVC + Security tests for {@link ShowtimeController} covering lifecycle fields
 * and manager-only {@code PATCH /api/showtimes/{id}/price} validation.
 */
@WebMvcTest(ShowtimeController.class)
@Import({SecurityConfig.class, ApiErrorResponseWriter.class})
class ShowtimeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ShowtimeService showtimeService;

    @MockitoBean
    private CatalogCleanupService catalogCleanupService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void updatePrice_withoutJwt_returns401() throws Exception {
        mockMvc.perform(patch("/api/showtimes/5/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 1200.00}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updatePrice_withValidJwtAndPositivePrice_returns200() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(showtimeService.updateShowtimePrice(5L, new BigDecimal("1200.00")))
                .willReturn(new ShowtimeResponse(
                        5L,
                        10L,
                        "Dune: Part Two",
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(18, 0),
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(20, 46),
                        new BigDecimal("1200.00"),
                        60,
                        10,
                        true,
                        ShowtimeLifecycleStatus.UPCOMING,
                        true
                ));

        mockMvc.perform(patch("/api/showtimes/5/price")
                        .header("Authorization", "Bearer valid-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 1200.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(1200.00))
                .andExpect(jsonPath("$.lifecycleStatus").value("UPCOMING"))
                .andExpect(jsonPath("$.bookable").value(true));
    }

    @Test
    void updatePrice_withZeroOrNegativePrice_returns400() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);

        mockMvc.perform(patch("/api/showtimes/5/price")
                        .header("Authorization", "Bearer valid-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 0.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.price").value("Ticket price must be greater than zero"));

        mockMvc.perform(patch("/api/showtimes/5/price")
                        .header("Authorization", "Bearer valid-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": -50.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.price").value("Ticket price must be greater than zero"));
    }

    @Test
    void getShowtimeById_exposesLifecycleAndBookableFields() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(showtimeService.getShowtimeById(5L))
                .willReturn(new ShowtimeResponse(
                        5L,
                        10L,
                        "Dune: Part Two",
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(18, 0),
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(20, 46),
                        new BigDecimal("1500.00"),
                        60,
                        10,
                        false,
                        ShowtimeLifecycleStatus.IN_PROGRESS,
                        false
                ));

        mockMvc.perform(get("/api/showtimes/5")
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.bookable").value(false));
    }

    @Test
    void deleteShowtime_withValidJwt_returns204() throws Exception {
        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);

        mockMvc.perform(delete("/api/showtimes/5")
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isNoContent());

        verify(catalogCleanupService).deleteShowtime(5L);
    }
}
