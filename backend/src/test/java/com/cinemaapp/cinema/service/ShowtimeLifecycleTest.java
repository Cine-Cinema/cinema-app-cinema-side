package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.dto.ReservationRequest;
import com.cinemaapp.cinema.dto.ReservationResultResponse;
import com.cinemaapp.cinema.dto.ShowtimeResponse;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.enums.ShowtimeLifecycleStatus;
import com.cinemaapp.cinema.kafka.CatalogAfterCommitListener;
import com.cinemaapp.cinema.kafka.CatalogKafkaProducer;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ReservationRepository;
import com.cinemaapp.cinema.repository.ReservationSeatRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;
import com.cinemaapp.cinema.scheduler.ShowtimeLifecycleScheduler;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Phase 1 tests covering ShowtimeLifecycleStatus, Asia/Colombo midnight crossings,
 * booking eligibility (active && now < start), automatic deactivation scheduler,
 * idempotency across repeated runs/restarts, and Kafka refresh event publication.
 */
@ExtendWith(MockitoExtension.class)
class ShowtimeLifecycleTest {

    @Mock
    private ShowtimeRepository showtimeRepository;

    @Mock
    private MovieRepository movieRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ReservationSeatRepository reservationSeatRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private CatalogSnapshotService catalogSnapshotService;

    @Mock
    private CatalogKafkaProducer catalogKafkaProducer;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Clock fixedColomboClock(int year, int month, int day, int hour, int minute) {
        Instant instant = LocalDateTime.of(year, month, day, hour, minute)
                .atZone(TimeConfig.CINEMA_TIME_ZONE)
                .toInstant();
        return Clock.fixed(instant, TimeConfig.CINEMA_TIME_ZONE);
    }

    private Showtime createShowtime(Long id, Long movieId, LocalDate date, LocalTime time, boolean active) {
        Showtime s = new Showtime(movieId, date, time, new BigDecimal("1500.00"), 60, 10);
        ReflectionTestUtils.setField(s, "id", id);
        s.setActive(active);
        return s;
    }

    private Movie createMovie(Long id, int durationMinutes) {
        Movie m = new Movie("Epic Movie", "Test description", durationMinutes);
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }

    @Test
    void futureShowtime_isUpcomingAndBookableWhenActive() {
        Clock clock = fixedColomboClock(2026, 12, 1, 17, 59);
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, clock);

        Showtime showtime = createShowtime(1L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), true);
        Movie movie = createMovie(10L, 180);

        given(showtimeRepository.findById(1L)).willReturn(Optional.of(showtime));
        given(movieRepository.findById(10L)).willReturn(Optional.of(movie));

        ShowtimeResponse response = service.getShowtimeById(1L);
        assertEquals(ShowtimeLifecycleStatus.UPCOMING, response.getLifecycleStatus());
        assertTrue(response.isBookable());
        assertTrue(response.isActive());
    }

    @Test
    void showtimeStartingNow_isInProgressAndNotBookable_andReservationRejectedImmediately() {
        Clock clock = fixedColomboClock(2026, 12, 1, 18, 0);
        ShowtimeService showtimeService = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, clock);
        ReservationService reservationService = new ReservationService(
                reservationRepository, reservationSeatRepository, showtimeRepository, validator, eventPublisher, clock
        );

        Showtime showtime = createShowtime(1L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), true);
        Movie movie = createMovie(10L, 180);

        given(showtimeRepository.findById(1L)).willReturn(Optional.of(showtime));
        given(movieRepository.findById(10L)).willReturn(Optional.of(movie));

        ShowtimeResponse response = showtimeService.getShowtimeById(1L);
        assertEquals(ShowtimeLifecycleStatus.IN_PROGRESS, response.getLifecycleStatus());
        assertFalse(response.isBookable());

        // Even while showtime.isActive() is still true (before scheduler runs), ReservationService MUST reject
        ReservationRequest req = new ReservationRequest();
        req.setReservationId("550e8400-e29b-41d4-a716-446655440000");
        req.setShowtimeId(1L);
        req.setCustomerId(25L);
        req.setCustomerName("Nimal Perera");
        req.setSeatNumbers(List.of(1, 2));

        given(reservationRepository.findById(req.getReservationId())).willReturn(Optional.empty());
        given(showtimeRepository.findByIdForUpdate(1L)).willReturn(Optional.of(showtime));
        given(reservationRepository.saveAndFlush(any(Reservation.class)))
                .willAnswer(inv -> inv.getArgument(0));

        ReservationResultResponse result = reservationService.processReservation(req);
        assertEquals(ReservationStatus.REJECTED, result.getStatus());
        assertEquals("Showtime has already started", result.getReason());
    }

    @Test
    void showtimeAlreadyStarted_isInProgressAndNotBookable() {
        Clock clock = fixedColomboClock(2026, 12, 1, 19, 30);
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, clock);

        Showtime showtime = createShowtime(1L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), false);
        Movie movie = createMovie(10L, 180);

        given(showtimeRepository.findById(1L)).willReturn(Optional.of(showtime));
        given(movieRepository.findById(10L)).willReturn(Optional.of(movie));

        ShowtimeResponse response = service.getShowtimeById(1L);
        assertEquals(ShowtimeLifecycleStatus.IN_PROGRESS, response.getLifecycleStatus());
        assertFalse(response.isBookable());
    }

    @Test
    void showtimeEndingAfterMidnight_handlesInProgressAndCompletedCorrectly() {
        // 23:00 + 180 mins = next day 02:00
        Showtime showtime = createShowtime(2L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(23, 0), false);
        Movie movie = createMovie(10L, 180);

        // At 00:30 next day -> still IN_PROGRESS
        Clock duringClock = fixedColomboClock(2026, 12, 2, 0, 30);
        ShowtimeService duringService = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, duringClock);
        given(showtimeRepository.findById(2L)).willReturn(Optional.of(showtime));
        given(movieRepository.findById(10L)).willReturn(Optional.of(movie));

        ShowtimeResponse during = duringService.getShowtimeById(2L);
        assertEquals(LocalDate.of(2026, 12, 2), during.getEndDate());
        assertEquals(LocalTime.of(2, 0), during.getEndTime());
        assertEquals(ShowtimeLifecycleStatus.IN_PROGRESS, during.getLifecycleStatus());
        assertFalse(during.isBookable());

        // At 02:00 next day -> COMPLETED
        Clock afterClock = fixedColomboClock(2026, 12, 2, 2, 0);
        ShowtimeService afterService = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, afterClock);
        ShowtimeResponse completed = afterService.getShowtimeById(2L);
        assertEquals(ShowtimeLifecycleStatus.COMPLETED, completed.getLifecycleStatus());
        assertFalse(completed.isBookable());
    }

    @Test
    void completedShowtime_isCompletedAndNotBookable() {
        Clock clock = fixedColomboClock(2026, 12, 1, 21, 5);
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, clock);

        Showtime showtime = createShowtime(3L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), false);
        Movie movie = createMovie(10L, 180);

        given(showtimeRepository.findById(3L)).willReturn(Optional.of(showtime));
        given(movieRepository.findById(10L)).willReturn(Optional.of(movie));

        ShowtimeResponse response = service.getShowtimeById(3L);
        assertEquals(ShowtimeLifecycleStatus.COMPLETED, response.getLifecycleStatus());
        assertFalse(response.isBookable());
    }

    @Test
    void manuallyInactiveFutureShowtime_isUpcomingButNotBookable() {
        Clock clock = fixedColomboClock(2026, 12, 1, 12, 0);
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, clock);

        Showtime showtime = createShowtime(4L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), false);
        Movie movie = createMovie(10L, 180);

        given(showtimeRepository.findById(4L)).willReturn(Optional.of(showtime));
        given(movieRepository.findById(10L)).willReturn(Optional.of(movie));

        ShowtimeResponse response = service.getShowtimeById(4L);
        assertEquals(ShowtimeLifecycleStatus.UPCOMING, response.getLifecycleStatus());
        assertFalse(response.isActive());
        assertFalse(response.isBookable());
    }

    @Test
    void reactivateExpiredShowtime_isRejectedWith400() {
        Clock clock = fixedColomboClock(2026, 12, 1, 18, 1);
        ShowtimeService service = new ShowtimeService(showtimeRepository, movieRepository, eventPublisher, clock);

        Showtime expired = createShowtime(5L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), false);
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(expired));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.updateShowtimeStatus(5L, true)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(showtimeRepository, never()).saveAndFlush(any());
    }

    @Test
    void schedulerRepeatedExecutions_onlyDeactivateOnceAndDoNotUpdateInactiveShowtimes() {
        Clock clock = fixedColomboClock(2026, 12, 1, 18, 5);
        ShowtimeLifecycleService lifecycleService = new ShowtimeLifecycleService(
                showtimeRepository, eventPublisher, clock
        );
        ShowtimeLifecycleScheduler scheduler = new ShowtimeLifecycleScheduler(lifecycleService);

        Showtime expiredActive = createShowtime(6L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), true);
        Showtime futureActive = createShowtime(7L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(21, 0), true);

        // First run: findByActiveTrue returns [6, 7]; only 6 is expired
        given(showtimeRepository.findByActiveTrue()).willReturn(List.of(expiredActive, futureActive));
        given(showtimeRepository.findByIdForUpdate(6L)).willReturn(Optional.of(expiredActive));
        given(showtimeRepository.saveAndFlush(expiredActive)).willReturn(expiredActive);

        int firstCount = scheduler.deactivateExpiredShowtimes();
        assertEquals(1, firstCount);
        assertFalse(expiredActive.isActive());
        assertEquals(new BigDecimal("1500.00"), expiredActive.getPrice());
        verify(showtimeRepository, times(1)).saveAndFlush(expiredActive);

        ArgumentCaptor<CatalogRefreshRequestedEvent> eventCaptor =
                ArgumentCaptor.forClass(CatalogRefreshRequestedEvent.class);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        assertEquals(6L, eventCaptor.getValue().showtimeId());

        // Second run: 6 is now inactive, so findByActiveTrue returns only [7] (future)
        given(showtimeRepository.findByActiveTrue()).willReturn(List.of(futureActive));
        int secondCount = scheduler.deactivateExpiredShowtimes();
        assertEquals(0, secondCount);
        verify(showtimeRepository, times(1)).saveAndFlush(any());
    }

    @Test
    void kafkaUpdateAfterDeactivation_publishesUpdatedSnapshot() {
        CatalogAfterCommitListener listener = new CatalogAfterCommitListener(
                catalogSnapshotService, catalogKafkaProducer
        );
        Map<String, Object> snapshot = Map.of("showtimeId", 6L, "active", false);
        given(catalogSnapshotService.buildSnapshot(6L)).willReturn(snapshot);

        listener.onCatalogRefreshRequested(new CatalogRefreshRequestedEvent(6L));

        verify(catalogKafkaProducer).publishSnapshot(snapshot);
    }

    @Test
    void backendRestartWithExpiredActiveRecords_deactivatesAllExpiredAndSurvivesSingleError() {
        Clock clock = fixedColomboClock(2026, 12, 2, 10, 0);
        ShowtimeLifecycleService lifecycleService = new ShowtimeLifecycleService(
                showtimeRepository, eventPublisher, clock
        );
        ShowtimeLifecycleScheduler scheduler = new ShowtimeLifecycleScheduler(lifecycleService);

        Showtime stale1 = createShowtime(8L, 10L, LocalDate.of(2026, 11, 29), LocalTime.of(14, 0), true);
        Showtime stale2Fails = createShowtime(9L, 10L, LocalDate.of(2026, 11, 30), LocalTime.of(18, 0), true);
        Showtime stale3 = createShowtime(10L, 10L, LocalDate.of(2026, 12, 1), LocalTime.of(20, 0), true);

        given(showtimeRepository.findByActiveTrue()).willReturn(List.of(stale1, stale2Fails, stale3));
        given(showtimeRepository.findByIdForUpdate(8L)).willReturn(Optional.of(stale1));
        given(showtimeRepository.findByIdForUpdate(9L)).willThrow(new RuntimeException("Simulated transient DB lock failure"));
        given(showtimeRepository.findByIdForUpdate(10L)).willReturn(Optional.of(stale3));
        given(showtimeRepository.saveAndFlush(any(Showtime.class))).willAnswer(inv -> inv.getArgument(0));

        // Must NOT throw despite stale2Fails failing; stale1 and stale3 both deactivate cleanly
        int count = scheduler.deactivateExpiredShowtimes();
        assertEquals(2, count);
        assertFalse(stale1.isActive());
        assertTrue(stale2Fails.isActive());
        assertFalse(stale3.isActive());
        verify(eventPublisher, times(2)).publishEvent(any(CatalogRefreshRequestedEvent.class));
    }
}
