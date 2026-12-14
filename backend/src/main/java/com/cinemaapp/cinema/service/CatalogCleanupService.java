package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.dto.MoviePurgeResponse;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.ReservationArchive;
import com.cinemaapp.cinema.entity.ReservationSeat;
import com.cinemaapp.cinema.entity.ReservationSeatHistory;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.exception.ResourceNotFoundException;
import com.cinemaapp.cinema.kafka.CatalogShowtimeDeletedEvent;
import com.cinemaapp.cinema.repository.MovieImageRepository;
import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ReservationArchiveRepository;
import com.cinemaapp.cinema.repository.ReservationRepository;
import com.cinemaapp.cinema.repository.ReservationSeatHistoryRepository;
import com.cinemaapp.cinema.repository.ReservationSeatRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service that permanently deletes finished showtimes ({@code DELETE /api/showtimes/{id}})
 * and safely purges archived movies with all their child data ({@code POST /api/movies/{id}/purge}).
 *
 * <p>Safety rules:
 * <ol>
 *   <li>Upcoming or in-progress showtimes can never be deleted.</li>
 *   <li>Deletion is blocked if there are unpaid ({@code CONFIRMED}) bookings.</li>
 *   <li>Saves {@code PAID}, {@code CANCELLED}, and {@code REJECTED} booking and payment history
 *       in {@code reservation_archive} before deleting.</li>
 *   <li>Global lock order: write-locks {@code Showtime} rows in ID order.</li>
 *   <li>Deletes child rows in foreign-key order ({@code reservation_seat} → {@code reservation_seat_history}
 *       → {@code reservation} → {@code showtime} → {@code movie_image} → {@code movie}).</li>
 * </ol>
 */
@Service
public class CatalogCleanupService {

    private static final Logger logger =
            LoggerFactory.getLogger(CatalogCleanupService.class);

    private final MovieRepository movieRepository;
    private final MovieImageRepository movieImageRepository;
    private final ShowtimeRepository showtimeRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationSeatRepository reservationSeatRepository;
    private final ReservationSeatHistoryRepository reservationSeatHistoryRepository;
    private final ReservationArchiveRepository reservationArchiveRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** Convenience constructor that uses the default Asia/Colombo clock. */
    public CatalogCleanupService(
            MovieRepository movieRepository,
            MovieImageRepository movieImageRepository,
            ShowtimeRepository showtimeRepository,
            ReservationRepository reservationRepository,
            ReservationSeatRepository reservationSeatRepository,
            ReservationSeatHistoryRepository reservationSeatHistoryRepository,
            ReservationArchiveRepository reservationArchiveRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this(
                movieRepository,
                movieImageRepository,
                showtimeRepository,
                reservationRepository,
                reservationSeatRepository,
                reservationSeatHistoryRepository,
                reservationArchiveRepository,
                eventPublisher,
                Clock.system(TimeConfig.CINEMA_TIME_ZONE)
        );
    }

    @Autowired
    public CatalogCleanupService(
            MovieRepository movieRepository,
            MovieImageRepository movieImageRepository,
            ShowtimeRepository showtimeRepository,
            ReservationRepository reservationRepository,
            ReservationSeatRepository reservationSeatRepository,
            ReservationSeatHistoryRepository reservationSeatHistoryRepository,
            ReservationArchiveRepository reservationArchiveRepository,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.movieRepository = movieRepository;
        this.movieImageRepository = movieImageRepository;
        this.showtimeRepository = showtimeRepository;
        this.reservationRepository = reservationRepository;
        this.reservationSeatRepository = reservationSeatRepository;
        this.reservationSeatHistoryRepository = reservationSeatHistoryRepository;
        this.reservationArchiveRepository = reservationArchiveRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Permanently deletes a finished showtime from the database after saving its
     * history in {@code reservation_archive}.
     */
    @Transactional
    public void deleteShowtime(Long showtimeId) {
        showtimeRepository.acquireScheduleLock();
        // 1. Lock the showtime row to prevent bookings, payments, or cancellations at the same time
        Showtime showtime = showtimeRepository.findByIdForUpdate(showtimeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Showtime not found with id: " + showtimeId
                ));

        Movie movie = movieRepository.findById(showtime.getMovieId())
                .orElseThrow(() -> new IllegalStateException(
                        "Movie missing for showtime ID: " + showtimeId
                ));

        LocalDateTime now = LocalDateTime.now(clock);
        validateShowtimeEligibleForDeletion(showtime, movie, now);

        int archivedCount = snapshotAndDeleteShowtimeChildren(showtime, movie, now);

        showtimeRepository.delete(showtime);
        showtimeRepository.flush();

        // Publish an event so the AFTER_COMMIT listener sends a tombstone signal
        eventPublisher.publishEvent(new CatalogShowtimeDeletedEvent(showtimeId));

        logger.info(
                "Showtime permanently deleted: showtimeId={}, archivedReservations={}",
                showtimeId,
                archivedCount
        );
    }

    /**
     * Permanently purges an archived movie along with all its finished showtimes,
     * poster, and child records in one transaction.
     */
    @Transactional
    public MoviePurgeResponse purgeMovie(Long movieId) {
        showtimeRepository.acquireScheduleLock();
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movie not found with id: " + movieId
                ));

        if (!movie.isArchived()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Archive the movie first before permanently purging it"
            );
        }

        LocalDateTime now = LocalDateTime.now(clock);

        // 1. Write-lock all showtimes in ID order to prevent deadlocks
        List<Showtime> showtimes = showtimeRepository
                .findByMovieIdOrderByShowDateAscShowTimeAsc(movieId)
                .stream()
                .sorted(Comparator.comparing(Showtime::getId))
                .toList();

        List<Showtime> lockedShowtimes = new ArrayList<>();
        for (Showtime candidate : showtimes) {
            Showtime locked = showtimeRepository.findByIdForUpdate(candidate.getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Showtime not found with id: " + candidate.getId()
                    ));
            validateShowtimeEligibleForDeletion(locked, movie, now);
            lockedShowtimes.add(locked);
        }

        // 2. Archive history for each showtime and delete child tables in order
        int totalArchivedReservations = 0;
        List<Long> deletedShowtimeIds = new ArrayList<>();
        for (Showtime lockedShowtime : lockedShowtimes) {
            totalArchivedReservations +=
                    snapshotAndDeleteShowtimeChildren(lockedShowtime, movie, now);
            deletedShowtimeIds.add(lockedShowtime.getId());
            showtimeRepository.delete(lockedShowtime);
        }
        if (!lockedShowtimes.isEmpty()) {
            showtimeRepository.flush();
        }

        // 3. Delete the movie poster if one exists
        boolean posterDeleted = false;
        if (movieImageRepository.existsById(movieId)) {
            movieImageRepository.deleteById(movieId);
            movieImageRepository.flush();
            posterDeleted = true;
        }

        // 4. Finally delete the parent Movie row
        String movieTitle = movie.getTitle();
        movieRepository.delete(movie);
        movieRepository.flush();

        // 5. Publish deletion events for the deleted showtime IDs after commit
        for (Long deletedId : deletedShowtimeIds) {
            eventPublisher.publishEvent(new CatalogShowtimeDeletedEvent(deletedId));
        }

        logger.info(
                "Movie permanently purged: movieId={}, deletedShowtimes={}, archivedReservations={}, posterDeleted={}",
                movieId,
                deletedShowtimeIds.size(),
                totalArchivedReservations,
                posterDeleted
        );

        return new MoviePurgeResponse(
                movieId,
                movieTitle,
                deletedShowtimeIds.size(),
                totalArchivedReservations,
                posterDeleted,
                now
        );
    }

    private void validateShowtimeEligibleForDeletion(
            Showtime showtime,
            Movie movie,
            LocalDateTime now
    ) {
        LocalDateTime start = LocalDateTime.of(
                showtime.getShowDate(),
                showtime.getShowTime()
        );
        LocalDateTime end = start.plusMinutes(movie.getDurationMinutes());

        // Upcoming or in-progress screenings can never be deleted
        if (now.isBefore(end)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot permanently delete upcoming or in-progress showtime ID: "
                            + showtime.getId()
            );
        }

        // Block deletion if there are unpaid or uncancelled CONFIRMED reservations
        List<Reservation> unsettled = reservationRepository.findByShowtimeIdAndStatusIn(
                showtime.getId(),
                List.of(ReservationStatus.CONFIRMED)
        );
        if (!unsettled.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Showtime ID " + showtime.getId()
                            + " has unsettled CONFIRMED reservations. Mark them paid or cancel them first."
            );
        }
    }

    private int snapshotAndDeleteShowtimeChildren(
            Showtime showtime,
            Movie movie,
            LocalDateTime now
    ) {
        Long showtimeId = showtime.getId();
        List<Reservation> reservations = reservationRepository.findByShowtimeId(showtimeId);

        if (!reservations.isEmpty()) {
            List<ReservationArchive> archiveRows = new ArrayList<>();
            for (Reservation reservation : reservations) {
                String seatCsv = resolveSeatCsv(reservation);
                archiveRows.add(new ReservationArchive(
                        reservation.getId(),
                        showtimeId,
                        movie.getId(),
                        movie.getTitle(),
                        showtime.getShowDate(),
                        showtime.getShowTime(),
                        reservation.getCustomerId(),
                        reservation.getCustomerName(),
                        seatCsv,
                        reservation.getTotalAmount(),
                        reservation.getStatus().name(),
                        reservation.getReason(),
                        reservation.getCreatedAt() != null ? reservation.getCreatedAt() : now,
                        reservation.getCancelledAt(),
                        now
                ));
            }
            reservationArchiveRepository.saveAllAndFlush(archiveRows);
        }

        // Strict dependency order: child tables BEFORE parent reservation & showtime
        reservationSeatRepository.deleteByShowtimeId(showtimeId);
        reservationSeatRepository.flush();

        reservationSeatHistoryRepository.deleteByShowtimeId(showtimeId);
        reservationSeatHistoryRepository.flush();

        reservationRepository.deleteByShowtimeId(showtimeId);
        reservationRepository.flush();

        return reservations.size();
    }

    private String resolveSeatCsv(Reservation reservation) {
        List<Integer> seats = reservationSeatRepository
                .findById_ReservationId(reservation.getId())
                .stream()
                .map(ReservationSeat::getSeatNumber)
                .sorted()
                .toList();

        if (seats.isEmpty() && reservation.getStatus() == ReservationStatus.CANCELLED) {
            seats = reservationSeatHistoryRepository
                    .findById_ReservationIdOrderById_SeatNumberAsc(reservation.getId())
                    .stream()
                    .map(ReservationSeatHistory::getSeatNumber)
                    .toList();
        }

        return seats.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }
}
