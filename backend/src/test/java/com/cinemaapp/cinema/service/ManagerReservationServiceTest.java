package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.dto.ManagerReservationResponse;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.ReservationSeat;
import com.cinemaapp.cinema.entity.ReservationSeatHistory;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.exception.ResourceNotFoundException;
import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ReservationArchiveRepository;
import com.cinemaapp.cinema.repository.ReservationRepository;
import com.cinemaapp.cinema.repository.ReservationSeatHistoryRepository;
import com.cinemaapp.cinema.repository.ReservationSeatRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link ManagerReservationService} covering listing, UUID validation,
 * {@code CONFIRMED -> PAID} transitions, idempotent retries, and {@code REJECTED} guards.
 */
@ExtendWith(MockitoExtension.class)
class ManagerReservationServiceTest {

    private static final String VALID_ID = "550e8400-e29b-41d4-a716-446655440000";

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ReservationSeatRepository reservationSeatRepository;

    @Mock
    private ReservationSeatHistoryRepository reservationSeatHistoryRepository;

    @Mock
    private ReservationArchiveRepository reservationArchiveRepository;

    @Mock
    private ShowtimeRepository showtimeRepository;

    @Mock
    private MovieRepository movieRepository;

    private ManagerReservationService service;

    @BeforeEach
    void setUp() {
        service = new ManagerReservationService(
                reservationRepository,
                reservationSeatRepository,
                reservationSeatHistoryRepository,
                reservationArchiveRepository,
                showtimeRepository,
                movieRepository
        );
    }

    @Test
    void listReservations_returnsSeatsAndMovieTitlesNewestFirst() {
        Reservation reservation = new Reservation(
                VALID_ID, 6L, 25L, "John Silva",
                ReservationStatus.CONFIRMED, null, new BigDecimal("3000.00")
        );
        Showtime showtime = new Showtime(
                1L, LocalDate.of(2027, 1, 15), LocalTime.of(10, 0),
                new BigDecimal("1500.00"), 60, 10
        );
        Movie movie = new Movie("Avengers: Endgame", "Action", 181);

        given(reservationRepository.findAllByOrderByCreatedAtDesc())
                .willReturn(List.of(reservation));
        given(reservationSeatRepository.findById_ReservationIdInOrderById_SeatNumberAsc(List.of(VALID_ID)))
                .willReturn(List.of(
                        new ReservationSeat(VALID_ID, 6L, 1),
                        new ReservationSeat(VALID_ID, 6L, 2)
                ));
        given(showtimeRepository.findAllById(any()))
                .willReturn(List.of(showtime));
        given(movieRepository.findAllById(any()))
                .willReturn(List.of(movie));

        List<ManagerReservationResponse> results = service.listReservations(null, null);

        assertEquals(1, results.size());
        assertEquals(VALID_ID, results.get(0).getReservationId());
        assertEquals(List.of(1, 2), results.get(0).getSeatNumbers());
        assertEquals(ReservationStatus.CONFIRMED, results.get(0).getStatus());
        assertEquals(new BigDecimal("3000.00"), results.get(0).getTotalAmount());
    }

    @Test
    void listReservations_rejectsNonPositiveShowtimeId() {
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.listReservations(0L, null)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void markAsPaid_transitionsConfirmedToPaidAndPreservesSeats() {
        Reservation confirmed = new Reservation(
                VALID_ID, 6L, 25L, "John Silva",
                ReservationStatus.CONFIRMED, null, new BigDecimal("3000.00")
        );
        given(reservationRepository.findByIdForUpdate(VALID_ID))
                .willReturn(Optional.of(confirmed));
        given(reservationRepository.saveAndFlush(confirmed))
                .willReturn(confirmed);
        given(reservationSeatRepository.findById_ReservationId(VALID_ID))
                .willReturn(List.of(
                        new ReservationSeat(VALID_ID, 6L, 2),
                        new ReservationSeat(VALID_ID, 6L, 1)
                ));
        given(showtimeRepository.findById(6L))
                .willReturn(Optional.empty());

        ManagerReservationResponse result = service.markAsPaid(VALID_ID);

        assertEquals(ReservationStatus.PAID, result.getStatus());
        assertEquals(List.of(1, 2), result.getSeatNumbers());
        verify(reservationRepository).saveAndFlush(confirmed);
    }

    @Test
    void markAsPaid_isIdempotentWhenAlreadyPaid() {
        Reservation alreadyPaid = new Reservation(
                VALID_ID, 6L, 25L, "John Silva",
                ReservationStatus.PAID, null, new BigDecimal("3000.00")
        );
        given(reservationRepository.findByIdForUpdate(VALID_ID))
                .willReturn(Optional.of(alreadyPaid));
        given(reservationSeatRepository.findById_ReservationId(VALID_ID))
                .willReturn(List.of(new ReservationSeat(VALID_ID, 6L, 1)));
        given(showtimeRepository.findById(6L))
                .willReturn(Optional.empty());

        ManagerReservationResponse result = service.markAsPaid(VALID_ID);

        assertEquals(ReservationStatus.PAID, result.getStatus());
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void markAsPaid_rejectsRejectedReservation() {
        Reservation rejected = new Reservation(
                VALID_ID, 6L, 25L, "John Silva",
                ReservationStatus.REJECTED, "Seat 1 is already reserved", BigDecimal.ZERO
        );
        given(reservationRepository.findByIdForUpdate(VALID_ID))
                .willReturn(Optional.of(rejected));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.markAsPaid(VALID_ID)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void markAsPaid_rejectsInvalidUuidWith400() {
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.markAsPaid("not-a-uuid")
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void markAsPaid_throwsNotFoundWhenMissing() {
        given(reservationRepository.findByIdForUpdate(VALID_ID))
                .willReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.markAsPaid(VALID_ID)
        );
    }

    @Test
    void markAsPaid_rejectsCancelledReservationWith409() {
        Reservation cancelled = new Reservation(
                VALID_ID, 6L, 25L, "John Silva",
                ReservationStatus.CANCELLED, "Cancelled by customer", new BigDecimal("3000.00")
        );
        given(reservationRepository.findById(VALID_ID)).willReturn(Optional.of(cancelled));
        given(reservationRepository.findByIdForUpdate(VALID_ID)).willReturn(Optional.of(cancelled));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.markAsPaid(VALID_ID)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void listReservations_loadsSeatHistoryForCancelledReservations() {
        Reservation cancelled = new Reservation(
                VALID_ID, 6L, 25L, "John Silva",
                ReservationStatus.CANCELLED, "Cancelled by customer", new BigDecimal("3000.00")
        );
        given(reservationRepository.findAllByOrderByCreatedAtDesc()).willReturn(List.of(cancelled));
        given(reservationSeatRepository.findById_ReservationIdInOrderById_SeatNumberAsc(List.of(VALID_ID)))
                .willReturn(List.of());
        given(reservationSeatHistoryRepository.findById_ReservationIdInOrderById_SeatNumberAsc(List.of(VALID_ID)))
                .willReturn(List.of(new ReservationSeatHistory(VALID_ID, 6L, 1, null)));
        given(showtimeRepository.findAllById(any())).willReturn(List.of());

        List<ManagerReservationResponse> results = service.listReservations(null, null);
        assertEquals(1, results.size());
        assertEquals(ReservationStatus.CANCELLED, results.get(0).getStatus());
        assertEquals(List.of(1), results.get(0).getSeatNumbers());
    }
}
