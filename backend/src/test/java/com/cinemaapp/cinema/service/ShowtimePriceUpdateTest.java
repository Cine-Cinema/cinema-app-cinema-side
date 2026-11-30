package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.dto.ReservationRequest;
import com.cinemaapp.cinema.dto.ReservationResultResponse;
import com.cinemaapp.cinema.dto.ShowtimeRequest;
import com.cinemaapp.cinema.dto.ShowtimeResponse;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.repository.CinemaRepository;
import com.cinemaapp.cinema.repository.MovieImageRepository;
import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ReservationRepository;
import com.cinemaapp.cinema.repository.ReservationSeatRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Phase 2 tests covering safe ticket price updates, preservation of historical
 * CONFIRMED/PAID reservation totals, stale-price revalidation, and Kafka catalog updates.
 */
@ExtendWith(MockitoExtension.class)
class ShowtimePriceUpdateTest {

    @Mock
    private ShowtimeRepository showtimeRepository;
    @Mock
    private MovieRepository movieRepository;
    @Mock
    private MovieImageRepository movieImageRepository;
    @Mock
    private CinemaRepository cinemaRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private ReservationSeatRepository reservationSeatRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private final Clock fixedClock = Clock.fixed(
            LocalDateTime.of(2026, 12, 1, 10, 0)
                    .atZone(TimeConfig.CINEMA_TIME_ZONE)
                    .toInstant(),
            TimeConfig.CINEMA_TIME_ZONE
    );

    private Showtime futureShowtime(BigDecimal price) {
        Showtime s = new Showtime(10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), price, 60, 10);
        ReflectionTestUtils.setField(s, "id", 5L);
        return s;
    }

    private Movie sampleMovie() {
        Movie m = new Movie("Dune: Part Two", "Sci-fi", 166);
        ReflectionTestUtils.setField(m, "id", 10L);
        return m;
    }

    @Test
    void priceUpdateWithoutReservations_updatesPriceAndPublishesCatalogRefresh() {
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, fixedClock);
        Showtime showtime = futureShowtime(new BigDecimal("1500.00"));
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(showtimeRepository.saveAndFlush(showtime)).willReturn(showtime);
        given(movieRepository.findById(10L)).willReturn(Optional.of(sampleMovie()));

        ShowtimeResponse response = service.updateShowtimePrice(5L, new BigDecimal("1200.00"));

        assertEquals(new BigDecimal("1200.00"), response.getPrice());
        verify(eventPublisher).publishEvent(new CatalogRefreshRequestedEvent(5L));
    }

    @Test
    void priceUpdateAfterConfirmedAndPaidReservations_preservesExistingTotalsAndUsesNewPriceForFutureBookings() {
        ShowtimeService showtimeService = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, fixedClock);
        ReservationService reservationService = new ReservationService(
                reservationRepository, reservationSeatRepository, showtimeRepository, validator, eventPublisher, fixedClock
        );

        Showtime showtime = futureShowtime(new BigDecimal("1500.00"));
        Reservation customerAConfirmed = new Reservation(
                "11111111-1111-1111-1111-111111111111",
                5L,
                100L,
                "Customer A",
                ReservationStatus.CONFIRMED,
                null,
                new BigDecimal("3000.00")
        );
        Reservation customerCPaid = new Reservation(
                "22222222-2222-2222-2222-222222222222",
                5L,
                101L,
                "Customer C",
                ReservationStatus.PAID,
                null,
                new BigDecimal("3000.00")
        );

        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(showtimeRepository.saveAndFlush(showtime)).willReturn(showtime);
        given(movieRepository.findById(10L)).willReturn(Optional.of(sampleMovie()));

        // Manager updates price from 1500.00 to 1200.00
        ShowtimeResponse updated = showtimeService.updateShowtimePrice(5L, new BigDecimal("1200.00"));
        assertEquals(new BigDecimal("1200.00"), updated.getPrice());

        // Historical reservations are NEVER recalculated or modified
        verify(reservationRepository, never()).save(any());
        verify(reservationRepository, never()).saveAndFlush(any());
        assertEquals(new BigDecimal("3000.00"), customerAConfirmed.getTotalAmount());
        assertEquals(new BigDecimal("3000.00"), customerCPaid.getTotalAmount());

        // New Customer B books 2 seats afterward -> total becomes 2400.00
        ReservationRequest customerBReq = new ReservationRequest();
        customerBReq.setReservationId("33333333-3333-3333-3333-333333333333");
        customerBReq.setShowtimeId(5L);
        customerBReq.setCustomerId(102L);
        customerBReq.setCustomerName("Customer B");
        customerBReq.setSeatNumbers(List.of(3, 4));
        customerBReq.setExpectedPrice(new BigDecimal("1200.00"));

        given(reservationRepository.findById(customerBReq.getReservationId())).willReturn(Optional.empty());
        given(showtimeRepository.findReservedSeatNumbers(5L)).willReturn(List.of(1, 2));
        given(reservationRepository.saveAndFlush(any(Reservation.class)))
                .willAnswer(inv -> inv.getArgument(0));
        given(reservationSeatRepository.saveAllAndFlush(any())).willAnswer(inv -> inv.getArgument(0));

        ReservationResultResponse bResult = reservationService.processReservation(customerBReq);
        assertEquals(ReservationStatus.CONFIRMED, bResult.getStatus());

        ArgumentCaptor<Reservation> savedCaptor = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).saveAndFlush(savedCaptor.capture());
        assertEquals(new BigDecimal("2400.00"), savedCaptor.getValue().getTotalAmount());
    }

    @Test
    void negativeOrZeroPrice_rejectedByService() {
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, fixedClock);

        ResponseStatusException neg = assertThrows(
                ResponseStatusException.class,
                () -> service.updateShowtimePrice(5L, new BigDecimal("-100.00"))
        );
        assertEquals(HttpStatus.BAD_REQUEST, neg.getStatusCode());

        ResponseStatusException zero = assertThrows(
                ResponseStatusException.class,
                () -> service.updateShowtimePrice(5L, BigDecimal.ZERO)
        );
        assertEquals(HttpStatus.BAD_REQUEST, zero.getStatusCode());
    }

    @Test
    void pastShowtimePriceUpdate_rejectedWith400() {
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, fixedClock);
        Showtime startedShowtime = new Showtime(10L, LocalDate.of(2026, 12, 1), LocalTime.of(9, 30), new BigDecimal("1500.00"), 60, 10);
        ReflectionTestUtils.setField(startedShowtime, "id", 6L);

        given(showtimeRepository.findByIdForUpdate(6L)).willReturn(Optional.of(startedShowtime));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.updateShowtimePrice(6L, new BigDecimal("1200.00"))
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(showtimeRepository, never()).saveAndFlush(any());
    }

    @Test
    void generalUpdateShowtime_stillBlocksPriceChangeWhenReservationsExist() {
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, fixedClock);
        Showtime showtime = futureShowtime(new BigDecimal("1500.00"));
        ShowtimeRequest req = new ShowtimeRequest();
        req.setMovieId(10L);
        req.setShowDate(LocalDate.of(2026, 12, 1));
        req.setShowTime(LocalTime.of(18, 0));
        req.setPrice(new BigDecimal("1200.00"));
        req.setTotalSeats(60);
        req.setSeatsPerRow(10);

        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(movieRepository.findById(10L)).willReturn(Optional.of(sampleMovie()));
        given(showtimeRepository.countCommittedReservations(5L)).willReturn(1L);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.updateShowtime(5L, req)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void staleExpectedPrice_isRejectedWithoutChargingHigherAmount() {
        ReservationService reservationService = new ReservationService(
                reservationRepository, reservationSeatRepository, showtimeRepository, validator, eventPublisher, fixedClock
        );
        // Manager already increased authoritative price from 1500.00 to 1800.00
        Showtime showtime = futureShowtime(new BigDecimal("1800.00"));

        ReservationRequest staleRequest = new ReservationRequest();
        staleRequest.setReservationId("44444444-4444-4444-4444-444444444444");
        staleRequest.setShowtimeId(5L);
        staleRequest.setCustomerId(105L);
        staleRequest.setCustomerName("Stale Price Fan");
        staleRequest.setSeatNumbers(List.of(7, 8));
        staleRequest.setExpectedPrice(new BigDecimal("1500.00"));

        given(reservationRepository.findById(staleRequest.getReservationId())).willReturn(Optional.empty());
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(reservationRepository.saveAndFlush(any(Reservation.class))).willAnswer(inv -> inv.getArgument(0));

        ReservationResultResponse result = reservationService.processReservation(staleRequest);
        assertEquals(ReservationStatus.REJECTED, result.getStatus());
        verify(reservationSeatRepository, never()).saveAllAndFlush(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void catalogSnapshotAndLocking_reflectsUpdatedPriceAndUsesPessimisticWriteLock() {
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, fixedClock);
        Showtime showtime = futureShowtime(new BigDecimal("1500.00"));
        Movie movie = sampleMovie();
        Cinema cinema = new Cinema();
        ReflectionTestUtils.setField(cinema, "id", 1L);
        cinema.setName("Cine Cinema");

        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(showtimeRepository.saveAndFlush(showtime)).willReturn(showtime);
        given(movieRepository.findById(10L)).willReturn(Optional.of(movie));

        service.updateShowtimePrice(5L, new BigDecimal("1200.00"));

        // Verify pessimistic write lock acquired BEFORE saving and publishing event
        var order = inOrder(showtimeRepository, eventPublisher);
        order.verify(showtimeRepository).findByIdForUpdate(5L);
        order.verify(showtimeRepository).saveAndFlush(showtime);
        order.verify(eventPublisher).publishEvent(new CatalogRefreshRequestedEvent(5L));

        // Verify CatalogSnapshotService reads the updated authoritative price
        CatalogSnapshotService snapshotService = new CatalogSnapshotService(
                cinemaRepository, movieRepository, movieImageRepository, showtimeRepository, 1L, fixedClock
        );
        given(showtimeRepository.findById(5L)).willReturn(Optional.of(showtime));
        given(cinemaRepository.findById(1L)).willReturn(Optional.of(cinema));
        given(movieImageRepository.existsById(10L)).willReturn(false);
        given(showtimeRepository.findReservedSeatNumbers(5L)).willReturn(List.of(1, 2));

        Map<String, Object> snapshot = snapshotService.buildSnapshot(5L);
        assertEquals(new BigDecimal("1200.00"), snapshot.get("price"));
    }
}
