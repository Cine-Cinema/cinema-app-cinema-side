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
 * කල් ඉකුත් වූ (completed) showtimes ස්ථිරව මකා දැමීම ({@code DELETE /api/showtimes/{id}})
 * සහ archived චිත්‍රපට සියලු දරුවන් සමඟ ආරක්ෂිතව ඉවත් කිරීම ({@code POST /api/movies/{id}/purge})
 * සිදු කරන Service පන්තියයි.
 *
 * <p>ආරක්ෂක නීති:
 * <ol>
 *   <li>Upcoming හෝ In-progress showtimes කිසිවිටෙකත් delete කළ නොහැක.</li>
 *   <li>Unsettled ({@code CONFIRMED}, ගෙවා නොමැති) bookings ඇත්නම් delete අවහිර කරයි.</li>
 *   <li>{@code PAID}, {@code CANCELLED}, {@code REJECTED} booking සහ ගෙවීම් ඉතිහාසය
 *       මකා දැමීමට පෙර {@code reservation_archive} වගුවේ ස්ථිරව snapshot කරයි.</li>
 *   <li>Global lock order: {@code Showtime} rows ID අනුපිළිවෙළට write lock කරයි.</li>
 *   <li>Foreign key order අනුව child rows ({@code reservation_seat} → {@code reservation_seat_history}
 *       → {@code reservation} → {@code showtime} → {@code movie_image} → {@code movie}) මකයි.</li>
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

    /** Default Asia/Colombo clock භාවිතා කරන convenience constructor එක. */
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
     * සම්පූර්ණ වූ showtime එකක්, එහි historical records {@code reservation_archive} තුළ
     * ආරක්ෂා කිරීමෙන් පසු database එකෙන් ස්ථිරව මකා දමයි.
     */
    @Transactional
    public void deleteShowtime(Long showtimeId) {
        // 1. සමගාමී booking/payment/cancellation වැළැක්වීමට showtime row එක lock කරයි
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

        // AFTER_COMMIT listener හට tombstone සංඥාව යැවීමට event publish කරයි
        eventPublisher.publishEvent(new CatalogShowtimeDeletedEvent(showtimeId));

        logger.info(
                "Showtime permanently deleted: showtimeId={}, archivedReservations={}",
                showtimeId,
                archivedCount
        );
    }

    /**
     * දැනටමත් archive කර ඇති චිත්‍රපටයක්, එහි සියලුම completed showtimes, poster,
     * සහ child records එක් transaction එකක් තුළ ස්ථිරව purge කරයි.
     */
    @Transactional
    public MoviePurgeResponse purgeMovie(Long movieId) {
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

        // 1. Deadlock වැළැක්වීමට ID අනුපිළිවෙළට showtimes සියල්ල write-lock කරයි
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

        // 2. සෑම showtime එකකම historical records archive කර child tables පිළිවෙළින් මකයි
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

        // 3. Movie poster එකක් තිබේ නම් මකා දමයි
        boolean posterDeleted = false;
        if (movieImageRepository.existsById(movieId)) {
            movieImageRepository.deleteById(movieId);
            movieImageRepository.flush();
            posterDeleted = true;
        }

        // 4. අවසානයේ parent Movie row එක මකා දමයි
        String movieTitle = movie.getTitle();
        movieRepository.delete(movie);
        movieRepository.flush();

        // 5. Commit වූ පසු deleted showtime IDs සඳහා deletion events publish කරයි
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

        // Upcoming හෝ In-progress screenings කිසිවිටෙකත් delete කළ නොහැක
        if (now.isBefore(end)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot permanently delete upcoming or in-progress showtime ID: "
                            + showtime.getId()
            );
        }

        // ගෙවා නොමැති / අවලංගු නොකළ (unsettled) CONFIRMED reservations ඇත්නම් අවහිර කරයි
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
