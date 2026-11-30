package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.dto.ManagerReservationResponse;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.ReservationArchive;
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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Manager-only service for viewing reservations (including cancelled seat history and
 * archived payment snapshots) and recording in-person payments.
 *
 * <p>Global lock order: {@code markAsPaid()} acquires {@code Showtime} lock first (when available)
 * and {@code Reservation} lock second so concurrent cancellation and payment cannot deadlock.
 */
@Service
public class ManagerReservationService {

    private static final Logger logger =
            LoggerFactory.getLogger(ManagerReservationService.class);

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );

    private final ReservationRepository reservationRepository;
    private final ReservationSeatRepository reservationSeatRepository;
    private final ReservationSeatHistoryRepository reservationSeatHistoryRepository;
    private final ReservationArchiveRepository reservationArchiveRepository;
    private final ShowtimeRepository showtimeRepository;
    private final MovieRepository movieRepository;

    /** Legacy tests සඳහා backward-compatible constructor. */
    public ManagerReservationService(
            ReservationRepository reservationRepository,
            ReservationSeatRepository reservationSeatRepository,
            ShowtimeRepository showtimeRepository,
            MovieRepository movieRepository
    ) {
        this(
                reservationRepository,
                reservationSeatRepository,
                null,
                null,
                showtimeRepository,
                movieRepository
        );
    }

    @Autowired
    public ManagerReservationService(
            ReservationRepository reservationRepository,
            ReservationSeatRepository reservationSeatRepository,
            ReservationSeatHistoryRepository reservationSeatHistoryRepository,
            ReservationArchiveRepository reservationArchiveRepository,
            ShowtimeRepository showtimeRepository,
            MovieRepository movieRepository
    ) {
        this.reservationRepository = reservationRepository;
        this.reservationSeatRepository = reservationSeatRepository;
        this.reservationSeatHistoryRepository = reservationSeatHistoryRepository;
        this.reservationArchiveRepository = reservationArchiveRepository;
        this.showtimeRepository = showtimeRepository;
        this.movieRepository = movieRepository;
    }

    /**
     * Lists reservations newest-first, optionally filtered by showtime ID and/or status.
     */
    @Transactional(readOnly = true)
    public List<ManagerReservationResponse> listReservations(
            Long showtimeId,
            ReservationStatus status
    ) {
        if (showtimeId != null && showtimeId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Showtime ID must be positive"
            );
        }

        List<Reservation> reservations;
        if (showtimeId != null && status != null) {
            reservations = reservationRepository
                    .findByShowtimeIdAndStatusOrderByCreatedAtDesc(showtimeId, status);
        } else if (showtimeId != null) {
            reservations = reservationRepository
                    .findByShowtimeIdOrderByCreatedAtDesc(showtimeId);
        } else if (status != null) {
            reservations = reservationRepository
                    .findByStatusOrderByCreatedAtDesc(status);
        } else {
            reservations = reservationRepository.findAllByOrderByCreatedAtDesc();
        }

        if (reservations.isEmpty()) {
            return List.of();
        }

        Map<String, List<Integer>> seatsByReservation = loadSeatsByReservation(reservations);
        Map<Long, String> movieTitlesByShowtime = loadMovieTitlesByShowtime(reservations);

        return reservations.stream()
                .map(reservation -> toResponse(
                        reservation,
                        seatsByReservation.getOrDefault(reservation.getId(), List.of()),
                        movieTitlesByShowtime.get(reservation.getShowtimeId())
                ))
                .toList();
    }

    /**
     * Retrieves a single reservation by its UUID string.
     */
    @Transactional(readOnly = true)
    public ManagerReservationResponse getReservation(String reservationId) {
        String validId = validateReservationId(reservationId);

        Reservation reservation = reservationRepository.findById(validId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation not found with id: " + validId
                ));

        List<Integer> seats = loadSeatsForSingleReservation(validId, reservation.getStatus());

        String movieTitle = loadMovieTitleForShowtime(reservation.getShowtimeId());

        return toResponse(reservation, seats, movieTitle);
    }

    /**
     * ස්ථිරව මකා දැමූ showtimes/movies වල ආරක්ෂිත ගෙවීම් හා booking ඉතිහාසය ({@code reservation_archive})
     * Manager හට පරීක්ෂා කිරීමට ලබා දෙයි.
     */
    @Transactional(readOnly = true)
    public List<ReservationArchive> listArchivedReservations() {
        if (reservationArchiveRepository == null) {
            return List.of();
        }
        return reservationArchiveRepository.findAllByOrderByArchivedAtDesc();
    }

    /**
     * Marks a {@code CONFIRMED} reservation as {@code PAID} inside a write-locked transaction.
     *
     * <p>Transitions permitted:
     * <ul>
     *   <li>{@code CONFIRMED -> PAID}: persists status change and returns updated DTO.</li>
     *   <li>{@code PAID -> PAID}: idempotent no-op returning current DTO.</li>
     *   <li>{@code REJECTED -> PAID}: rejected with HTTP 409 Conflict.</li>
     *   <li>{@code CANCELLED -> PAID}: rejected with HTTP 409 Conflict (concurrent payment/cancel protection).</li>
     * </ul>
     */
    @Transactional
    public ManagerReservationResponse markAsPaid(String reservationId) {
        String validId = validateReservationId(reservationId);

        // Global lock order: Showtime FIRST (when showtimeId is known), then Reservation SECOND.
        // Initial non-locking lookup helps determine showtimeId without reversing lock order.
        reservationRepository.findById(validId).ifPresent(initial -> {
            if (initial.getShowtimeId() != null) {
                showtimeRepository.findByIdForUpdate(initial.getShowtimeId());
            }
        });

        Reservation reservation = reservationRepository.findByIdForUpdate(validId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation not found with id: " + validId
                ));

        if (reservation.getStatus() == ReservationStatus.REJECTED) {
            logger.warn(
                    "Blocked payment update for rejected reservation: id={}",
                    validId
            );
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rejected reservations cannot be marked as paid"
            );
        }

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            logger.warn(
                    "Blocked payment update for cancelled reservation: id={}",
                    validId
            );
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cancelled reservations cannot be marked as paid"
            );
        }

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            reservation.setStatus(ReservationStatus.PAID);
            reservation = reservationRepository.saveAndFlush(reservation);
            logger.info(
                    "Manager marked reservation as PAID: id={}",
                    validId
            );
        } else {
            logger.info(
                    "Idempotent mark-paid request for already PAID reservation: id={}",
                    validId
            );
        }

        List<Integer> seats = loadSeatsForSingleReservation(validId, reservation.getStatus());

        String movieTitle = loadMovieTitleForShowtime(reservation.getShowtimeId());

        return toResponse(reservation, seats, movieTitle);
    }

    private String validateReservationId(String reservationId) {
        String trimmed = reservationId == null ? "" : reservationId.trim();
        if (!UUID_PATTERN.matcher(trimmed).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reservation ID must be a valid UUID string"
            );
        }
        return trimmed;
    }

    private List<Integer> loadSeatsForSingleReservation(
            String reservationId,
            ReservationStatus status
    ) {
        List<Integer> activeSeats = reservationSeatRepository
                .findById_ReservationId(reservationId)
                .stream()
                .map(ReservationSeat::getSeatNumber)
                .sorted()
                .toList();

        if (!activeSeats.isEmpty()
                || status != ReservationStatus.CANCELLED
                || reservationSeatHistoryRepository == null) {
            return activeSeats;
        }

        return reservationSeatHistoryRepository
                .findById_ReservationIdOrderById_SeatNumberAsc(reservationId)
                .stream()
                .map(ReservationSeatHistory::getSeatNumber)
                .toList();
    }

    private Map<String, List<Integer>> loadSeatsByReservation(
            List<Reservation> reservations
    ) {
        List<String> reservationIds = reservations.stream()
                .map(Reservation::getId)
                .toList();

        if (reservationIds.isEmpty()) {
            return Map.of();
        }

        Map<String, List<Integer>> seatMap = new HashMap<>();
        List<ReservationSeat> seats = reservationSeatRepository
                .findById_ReservationIdInOrderById_SeatNumberAsc(reservationIds);

        for (ReservationSeat seat : seats) {
            seatMap.computeIfAbsent(seat.getReservationId(), key -> new ArrayList<>())
                    .add(seat.getSeatNumber());
        }

        // CANCELLED bookings සඳහා active seats මකා ඇති බැවින් history වගුවෙන් මුල් ආසන ලබා ගනී
        if (reservationSeatHistoryRepository != null) {
            List<String> cancelledIds = reservations.stream()
                    .filter(r -> r.getStatus() == ReservationStatus.CANCELLED)
                    .map(Reservation::getId)
                    .filter(id -> !seatMap.containsKey(id))
                    .toList();

            if (!cancelledIds.isEmpty()) {
                List<ReservationSeatHistory> historySeats = reservationSeatHistoryRepository
                        .findById_ReservationIdInOrderById_SeatNumberAsc(cancelledIds);
                for (ReservationSeatHistory history : historySeats) {
                    seatMap.computeIfAbsent(history.getReservationId(), key -> new ArrayList<>())
                            .add(history.getSeatNumber());
                }
            }
        }
        return seatMap;
    }

    private Map<Long, String> loadMovieTitlesByShowtime(
            List<Reservation> reservations
    ) {
        Set<Long> showtimeIds = reservations.stream()
                .map(Reservation::getShowtimeId)
                .collect(Collectors.toSet());

        if (showtimeIds.isEmpty()) {
            return Map.of();
        }

        List<Showtime> showtimes = showtimeRepository.findAllById(showtimeIds);
        Set<Long> movieIds = showtimes.stream()
                .map(Showtime::getMovieId)
                .collect(Collectors.toSet());

        Map<Long, String> titlesByMovieId = movieIds.isEmpty()
                ? Map.of()
                : movieRepository.findAllById(movieIds)
                        .stream()
                        .collect(Collectors.toMap(Movie::getId, Movie::getTitle));

        Map<Long, String> titlesByShowtime = new HashMap<>();
        for (Showtime showtime : showtimes) {
            String title = titlesByMovieId.get(showtime.getMovieId());
            if (title != null) {
                titlesByShowtime.put(showtime.getId(), title);
            }
        }
        return titlesByShowtime;
    }

    private String loadMovieTitleForShowtime(Long showtimeId) {
        if (showtimeId == null) {
            return null;
        }
        return showtimeRepository.findById(showtimeId)
                .flatMap(showtime -> movieRepository.findById(showtime.getMovieId()))
                .map(Movie::getTitle)
                .orElse(null);
    }

    private ManagerReservationResponse toResponse(
            Reservation reservation,
            List<Integer> seatNumbers,
            String movieTitle
    ) {
        return new ManagerReservationResponse(
                reservation.getId(),
                reservation.getShowtimeId(),
                movieTitle,
                reservation.getCustomerId(),
                reservation.getCustomerName(),
                seatNumbers,
                reservation.getTotalAmount(),
                reservation.getStatus(),
                reservation.getReason(),
                reservation.getCreatedAt(),
                reservation.getCancelledAt()
        );
    }
}
