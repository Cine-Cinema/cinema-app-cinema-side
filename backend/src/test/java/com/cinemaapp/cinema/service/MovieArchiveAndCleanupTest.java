package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.dto.MoviePurgeResponse;
import com.cinemaapp.cinema.dto.MovieResponse;
import com.cinemaapp.cinema.dto.ReservationRequest;
import com.cinemaapp.cinema.dto.ReservationResultResponse;
import com.cinemaapp.cinema.dto.ShowtimeRequest;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.ReservationArchive;
import com.cinemaapp.cinema.entity.ReservationSeatHistory;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.kafka.CatalogShowtimeDeletedEvent;
import com.cinemaapp.cinema.repository.MovieImageRepository;
import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ReservationArchiveRepository;
import com.cinemaapp.cinema.repository.ReservationRepository;
import com.cinemaapp.cinema.repository.ReservationSeatHistoryRepository;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Phase 4 tests covering movie archiving/unarchiving, deactivation of active showtimes
 * without cancelling bookings, blocking new showtimes/bookings for archived movies,
 * safe completed showtime deletion with reservation_archive snapshots, and controlled movie purge.
 */
@ExtendWith(MockitoExtension.class)
class MovieArchiveAndCleanupTest {

    @Mock
    private MovieRepository movieRepository;
    @Mock
    private MovieImageRepository movieImageRepository;
    @Mock
    private MovieCatalogRefreshService movieCatalogRefreshService;
    @Mock
    private ShowtimeRepository showtimeRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private ReservationSeatRepository reservationSeatRepository;
    @Mock
    private ReservationSeatHistoryRepository reservationSeatHistoryRepository;
    @Mock
    private ReservationArchiveRepository reservationArchiveRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private final Clock clock = Clock.fixed(
            LocalDateTime.of(2026, 12, 10, 12, 0)
                    .atZone(TimeConfig.CINEMA_TIME_ZONE)
                    .toInstant(),
            TimeConfig.CINEMA_TIME_ZONE
    );

    private Movie movie(Long id, boolean archived) {
        Movie m = new Movie("Inception", "Sci-fi thriller", 148);
        ReflectionTestUtils.setField(m, "id", id);
        m.setArchived(archived);
        return m;
    }

    private Showtime showtime(Long id, Long movieId, LocalDate date, LocalTime time, boolean active) {
        Showtime s = new Showtime(movieId, date, time, new BigDecimal("1500.00"), 60, 10);
        ReflectionTestUtils.setField(s, "id", id);
        s.setActive(active);
        return s;
    }

    private MovieService movieService() {
        return new MovieService(
                movieRepository, movieImageRepository, movieCatalogRefreshService,
                showtimeRepository, eventPublisher, clock
        );
    }

    private CatalogCleanupService cleanupService() {
        return new CatalogCleanupService(
                movieRepository, movieImageRepository, showtimeRepository,
                reservationRepository, reservationSeatRepository,
                reservationSeatHistoryRepository, reservationArchiveRepository,
                eventPublisher, clock
        );
    }

    @Test
    void archiveMovie_deactivatesActiveShowtimesWithoutCancellingBookings_andUnarchiveDoesNotAutoReactivate() {
        Movie m = movie(1L, false);
        Showtime activeFuture = showtime(11L, 1L, LocalDate.of(2026, 12, 12), LocalTime.of(18, 0), true);
        Showtime inactivePast = showtime(12L, 1L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), false);

        given(movieRepository.findById(1L)).willReturn(Optional.of(m));
        given(movieRepository.saveAndFlush(m)).willReturn(m);
        given(movieImageRepository.existsById(1L)).willReturn(false);
        given(showtimeRepository.findByMovieIdOrderByShowDateAscShowTimeAsc(1L))
                .willReturn(List.of(inactivePast, activeFuture));
        given(showtimeRepository.findByIdForUpdate(11L)).willReturn(Optional.of(activeFuture));
        given(showtimeRepository.saveAndFlush(activeFuture)).willReturn(activeFuture);

        MovieResponse archived = movieService().archiveMovie(1L, true);
        assertTrue(archived.isArchived());
        assertNotNull(archived.getArchivedAt());
        assertFalse(activeFuture.isActive());

        // Existing bookings are NEVER cancelled or deleted when archiving a movie
        verify(reservationRepository, never()).deleteByShowtimeId(any());
        verify(reservationSeatRepository, never()).deleteByReservationId(any());
        verify(eventPublisher).publishEvent(new CatalogRefreshRequestedEvent(11L));

        // Unarchive restores movie without blindly re-activating showtime 11 or 12
        MovieResponse unarchived = movieService().archiveMovie(1L, false);
        assertFalse(unarchived.isArchived());
        assertNull(unarchived.getArchivedAt());
        assertFalse(activeFuture.isActive());
    }

    @Test
    void archivedMovie_blocksNewShowtimeCreationReactivationAndReservations() {
        Movie archivedMovie = movie(1L, true);
        ShowtimeService showtimeService = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, clock);

        ShowtimeRequest req = new ShowtimeRequest();
        req.setMovieId(1L);
        req.setShowDate(LocalDate.of(2026, 12, 15));
        req.setShowTime(LocalTime.of(18, 0));
        req.setPrice(new BigDecimal("1500.00"));
        req.setTotalSeats(60);
        req.setSeatsPerRow(10);

        given(movieRepository.findById(1L)).willReturn(Optional.of(archivedMovie));
        ResponseStatusException createEx = assertThrows(
                ResponseStatusException.class,
                () -> showtimeService.createShowtime(req)
        );
        assertEquals(HttpStatus.CONFLICT, createEx.getStatusCode());

        // Reactivating an inactive future showtime of an archived movie is also blocked
        Showtime inactiveShowtime = showtime(20L, 1L, LocalDate.of(2026, 12, 15), LocalTime.of(18, 0), false);
        given(showtimeRepository.findByIdForUpdate(20L)).willReturn(Optional.of(inactiveShowtime));
        ResponseStatusException statusEx = assertThrows(
                ResponseStatusException.class,
                () -> showtimeService.updateShowtimeStatus(20L, true)
        );
        assertEquals(HttpStatus.CONFLICT, statusEx.getStatusCode());

        // ReservationService rejects bookings for an archived movie even if showtime.active was true
        Showtime lingeringActive = showtime(21L, 1L, LocalDate.of(2026, 12, 15), LocalTime.of(20, 0), true);
        ReservationService reservationService = new ReservationService(
                reservationRepository, reservationSeatRepository, showtimeRepository,
                movieRepository, validator, eventPublisher, clock
        );
        ReservationRequest resReq = new ReservationRequest();
        resReq.setReservationId("550e8400-e29b-41d4-a716-446655440000");
        resReq.setShowtimeId(21L);
        resReq.setCustomerId(9L);
        resReq.setCustomerName("Fan User");
        resReq.setSeatNumbers(List.of(1));

        given(reservationRepository.findById(resReq.getReservationId())).willReturn(Optional.empty());
        given(showtimeRepository.findByIdForUpdate(21L)).willReturn(Optional.of(lingeringActive));
        given(reservationRepository.saveAndFlush(any(Reservation.class))).willAnswer(inv -> inv.getArgument(0));

        ReservationResultResponse result = reservationService.processReservation(resReq);
        assertEquals(ReservationStatus.REJECTED, result.getStatus());
        assertTrue(result.getReason().contains("archived"));
    }

    @Test
    void deleteShowtime_blocksUpcomingInProgressAndUnsettledBookings() {
        Movie m = movie(1L, false);
        // 1. Upcoming showtime (2026-12-10 18:00, now is 12:00)
        Showtime upcoming = showtime(30L, 1L, LocalDate.of(2026, 12, 10), LocalTime.of(18, 0), true);
        given(showtimeRepository.findByIdForUpdate(30L)).willReturn(Optional.of(upcoming));
        given(movieRepository.findById(1L)).willReturn(Optional.of(m));

        ResponseStatusException upcomingEx = assertThrows(
                ResponseStatusException.class,
                () -> cleanupService().deleteShowtime(30L)
        );
        assertEquals(HttpStatus.CONFLICT, upcomingEx.getStatusCode());

        // 2. In-progress showtime (started 10:30, ends 12:58, now is 12:00)
        Showtime inProgress = showtime(31L, 1L, LocalDate.of(2026, 12, 10), LocalTime.of(10, 30), false);
        given(showtimeRepository.findByIdForUpdate(31L)).willReturn(Optional.of(inProgress));
        ResponseStatusException progressEx = assertThrows(
                ResponseStatusException.class,
                () -> cleanupService().deleteShowtime(31L)
        );
        assertEquals(HttpStatus.CONFLICT, progressEx.getStatusCode());

        // 3. Completed showtime (2026-12-09 18:00) with unsettled CONFIRMED reservation
        Showtime completedUnsettled = showtime(32L, 1L, LocalDate.of(2026, 12, 9), LocalTime.of(18, 0), false);
        Reservation unsettled = new Reservation(
                "11111111-1111-1111-1111-111111111111", 32L, 5L, "Guest",
                ReservationStatus.CONFIRMED, null, new BigDecimal("1500.00")
        );
        given(showtimeRepository.findByIdForUpdate(32L)).willReturn(Optional.of(completedUnsettled));
        given(reservationRepository.findByShowtimeIdAndStatusIn(32L, List.of(ReservationStatus.CONFIRMED)))
                .willReturn(List.of(unsettled));

        ResponseStatusException unsettledEx = assertThrows(
                ResponseStatusException.class,
                () -> cleanupService().deleteShowtime(32L)
        );
        assertEquals(HttpStatus.CONFLICT, unsettledEx.getStatusCode());
        verify(showtimeRepository, never()).delete(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void deleteShowtime_onCompletedSettledShowtime_snapshotsHistoryAndDeletesInDependencyOrder() {
        Movie m = movie(1L, false);
        Showtime completed = showtime(33L, 1L, LocalDate.of(2026, 12, 8), LocalTime.of(18, 0), false);
        Reservation paid = new Reservation(
                "22222222-2222-2222-2222-222222222222", 33L, 8L, "Amal Silva",
                ReservationStatus.PAID, null, new BigDecimal("3000.00")
        );
        Reservation cancelled = new Reservation(
                "33333333-3333-3333-3333-333333333333", 33L, 9L, "Nimali",
                ReservationStatus.CANCELLED, "Cancelled by customer", new BigDecimal("1500.00")
        );

        given(showtimeRepository.findByIdForUpdate(33L)).willReturn(Optional.of(completed));
        given(movieRepository.findById(1L)).willReturn(Optional.of(m));
        given(reservationRepository.findByShowtimeIdAndStatusIn(33L, List.of(ReservationStatus.CONFIRMED)))
                .willReturn(List.of());
        given(reservationRepository.findByShowtimeId(33L)).willReturn(List.of(paid, cancelled));
        given(reservationSeatRepository.findById_ReservationId("22222222-2222-2222-2222-222222222222"))
                .willReturn(List.of(
                        new com.cinemaapp.cinema.entity.ReservationSeat("22222222-2222-2222-2222-222222222222", 33L, 1),
                        new com.cinemaapp.cinema.entity.ReservationSeat("22222222-2222-2222-2222-222222222222", 33L, 2)
                ));
        given(reservationSeatRepository.findById_ReservationId("33333333-3333-3333-3333-333333333333"))
                .willReturn(List.of());
        given(reservationSeatHistoryRepository.findById_ReservationIdOrderById_SeatNumberAsc("33333333-3333-3333-3333-333333333333"))
                .willReturn(List.of(new ReservationSeatHistory("33333333-3333-3333-3333-333333333333", 33L, 5, null)));
        given(reservationArchiveRepository.saveAllAndFlush(any())).willAnswer(inv -> inv.getArgument(0));

        cleanupService().deleteShowtime(33L);

        ArgumentCaptor<List<ReservationArchive>> archiveCaptor = ArgumentCaptor.forClass(List.class);
        verify(reservationArchiveRepository).saveAllAndFlush(archiveCaptor.capture());
        List<ReservationArchive> savedArchive = archiveCaptor.getValue();
        assertEquals(2, savedArchive.size());
        assertEquals("1,2", savedArchive.get(0).getSeatNumbers());
        assertEquals("PAID", savedArchive.get(0).getStatus());
        assertEquals("5", savedArchive.get(1).getSeatNumbers());

        // Child rows deleted strictly BEFORE parent reservation and showtime
        var order = inOrder(
                reservationArchiveRepository,
                reservationSeatRepository,
                reservationSeatHistoryRepository,
                reservationRepository,
                showtimeRepository,
                eventPublisher
        );
        order.verify(reservationArchiveRepository).saveAllAndFlush(any());
        order.verify(reservationSeatRepository).deleteByShowtimeId(33L);
        order.verify(reservationSeatHistoryRepository).deleteByShowtimeId(33L);
        order.verify(reservationRepository).deleteByShowtimeId(33L);
        order.verify(showtimeRepository).delete(completed);
        order.verify(eventPublisher).publishEvent(new CatalogShowtimeDeletedEvent(33L));
    }

    @Test
    void purgeMovie_requiresArchivedMovieAndPurgesPosterShowtimesAndMovieSafely() {
        Movie activeMovie = movie(1L, false);
        given(movieRepository.findById(1L)).willReturn(Optional.of(activeMovie));
        ResponseStatusException notArchivedEx = assertThrows(
                ResponseStatusException.class,
                () -> cleanupService().purgeMovie(1L)
        );
        assertEquals(HttpStatus.CONFLICT, notArchivedEx.getStatusCode());

        // Archived movie with 1 completed settled showtime and a poster
        Movie archivedMovie = movie(1L, true);
        Showtime completedShow = showtime(40L, 1L, LocalDate.of(2026, 12, 1), LocalTime.of(14, 0), false);
        given(movieRepository.findById(1L)).willReturn(Optional.of(archivedMovie));
        given(showtimeRepository.findByMovieIdOrderByShowDateAscShowTimeAsc(1L))
                .willReturn(List.of(completedShow));
        given(showtimeRepository.findByIdForUpdate(40L)).willReturn(Optional.of(completedShow));
        given(reservationRepository.findByShowtimeIdAndStatusIn(40L, List.of(ReservationStatus.CONFIRMED)))
                .willReturn(List.of());
        given(reservationRepository.findByShowtimeId(40L)).willReturn(List.of());
        given(movieImageRepository.existsById(1L)).willReturn(true);

        MoviePurgeResponse result = cleanupService().purgeMovie(1L);
        assertEquals(1L, result.getMovieId());
        assertEquals(1, result.getDeletedShowtimesCount());
        assertEquals(0, result.getArchivedReservationsCount());
        assertTrue(result.isPosterDeleted());

        verify(movieImageRepository).deleteById(1L);
        verify(movieRepository).delete(archivedMovie);
        verify(eventPublisher).publishEvent(new CatalogShowtimeDeletedEvent(40L));
    }
}
