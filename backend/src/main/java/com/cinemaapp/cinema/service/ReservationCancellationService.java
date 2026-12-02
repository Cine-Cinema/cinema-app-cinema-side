package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.dto.ReservationCancellationResult;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.ReservationSeat;
import com.cinemaapp.cinema.entity.ReservationSeatHistory;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.exception.ResourceNotFoundException;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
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
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Service that safely cancels unpaid ({@code CONFIRMED}) bookings ({@code CANCELLED}),
 * frees the {@code uq_showtime_seat} constraint in {@code reservation_seat}, and saves the
 * original seat history in {@code reservation_seat_history}.
 *
 * <p>Deadlock rule: every write action always locks the {@code Showtime} row first
 * ({@code findByIdForUpdate}), and then locks the {@code Reservation} row second.
 */
@Service
public class ReservationCancellationService {

    private static final Logger logger =
            LoggerFactory.getLogger(ReservationCancellationService.class);

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );

    private final ReservationRepository reservationRepository;
    private final ReservationSeatRepository reservationSeatRepository;
    private final ReservationSeatHistoryRepository reservationSeatHistoryRepository;
    private final ShowtimeRepository showtimeRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** Convenience constructor that uses the default Asia/Colombo clock. */
    public ReservationCancellationService(
            ReservationRepository reservationRepository,
            ReservationSeatRepository reservationSeatRepository,
            ReservationSeatHistoryRepository reservationSeatHistoryRepository,
            ShowtimeRepository showtimeRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this(
                reservationRepository,
                reservationSeatRepository,
                reservationSeatHistoryRepository,
                showtimeRepository,
                eventPublisher,
                Clock.system(TimeConfig.CINEMA_TIME_ZONE)
        );
    }

    @Autowired
    public ReservationCancellationService(
            ReservationRepository reservationRepository,
            ReservationSeatRepository reservationSeatRepository,
            ReservationSeatHistoryRepository reservationSeatHistoryRepository,
            ShowtimeRepository showtimeRepository,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.reservationRepository = reservationRepository;
        this.reservationSeatRepository = reservationSeatRepository;
        this.reservationSeatHistoryRepository = reservationSeatHistoryRepository;
        this.showtimeRepository = showtimeRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Customer-requested cancellation (sent from the Fan backend via Kafka or the Dev API).
     *
     * <p>Rules:
     * <ol>
     *   <li>The reservation must belong to the given {@code customerId}.</li>
     *   <li>The showtime must not have started yet ({@code now < showtimeStart}).</li>
     *   <li>The status must be {@code CONFIRMED} ({@code PAID} or {@code REJECTED} cannot be cancelled).</li>
     *   <li>If it is already {@code CANCELLED}, returns the same accepted result safely.</li>
     * </ol>
     *
     * <p>If a CANCEL message arrives before the booking is confirmed, no fake REJECTED row is
     * saved to the database (so a later CREATE message is not blocked).
     */
    @Transactional
    public ReservationCancellationResult cancelCustomerReservation(
            String reservationId,
            Long customerId,
            String rawReason
    ) {
        String validId = validateReservationId(reservationId);
        if (customerId == null || customerId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Customer ID must be positive"
            );
        }

        // 1. Look up without a lock to get showtimeId (handles CANCEL arriving before booking exists)
        Optional<Reservation> initialLookup = reservationRepository.findById(validId);
        if (initialLookup.isEmpty()) {
            logger.warn("Cancellation requested before reservation exists: id={}", validId);
            return new ReservationCancellationResult(
                    validId,
                    "REJECTED",
                    ReservationStatus.REJECTED,
                    "Reservation not found yet; cannot cancel before confirmation",
                    List.of(),
                    null
            );
        }

        // 2. Global lock order: Showtime FIRST, then Reservation (prevents deadlocks)
        Showtime showtime = showtimeRepository
                .findByIdForUpdate(initialLookup.get().getShowtimeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Showtime not found with id: " + initialLookup.get().getShowtimeId()
                ));

        Reservation reservation = reservationRepository.findByIdForUpdate(validId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation not found with id: " + validId
                ));

        // 3. Owner check (stops one Fan from cancelling another Fan's booking)
        if (!Objects.equals(reservation.getCustomerId(), customerId)) {
            logger.warn(
                    "Unauthorized cancellation attempt blocked: reservationId={}, requestedCustomerId={}",
                    validId,
                    customerId
            );
            return new ReservationCancellationResult(
                    validId,
                    "REJECTED",
                    reservation.getStatus(),
                    "Customer is not authorized to cancel this reservation",
                    List.of(),
                    reservation.getCancelledAt()
            );
        }

        // 4. Repeat cancellation idempotency check
        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            List<Integer> historySeats = loadHistorySeats(validId);
            return new ReservationCancellationResult(
                    validId,
                    "ACCEPTED",
                    ReservationStatus.CANCELLED,
                    reservation.getReason(),
                    historySeats,
                    reservation.getCancelledAt()
            );
        }

        // 5. Block cancelling PAID or REJECTED bookings through normal customer flow
        if (reservation.getStatus() == ReservationStatus.PAID) {
            return new ReservationCancellationResult(
                    validId,
                    "REJECTED",
                    ReservationStatus.PAID,
                    "Paid reservations cannot be cancelled through customer cancellation",
                    List.of(),
                    null
            );
        }
        if (reservation.getStatus() == ReservationStatus.REJECTED) {
            return new ReservationCancellationResult(
                    validId,
                    "REJECTED",
                    ReservationStatus.REJECTED,
                    "Rejected reservations cannot be cancelled",
                    List.of(),
                    null
            );
        }

        // 6. Block customer cancellation after the screening has started
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime showtimeStart = LocalDateTime.of(
                showtime.getShowDate(),
                showtime.getShowTime()
        );
        if (!now.isBefore(showtimeStart)) {
            return new ReservationCancellationResult(
                    validId,
                    "REJECTED",
                    reservation.getStatus(),
                    "Cannot cancel reservation after showtime has started",
                    List.of(),
                    null
            );
        }

        String cleanReason = sanitizeReason(rawReason, "Cancelled by customer");
        return executeCancellation(reservation, showtime, cleanReason, now);
    }

    /**
     * Used by the signed-in Cinema Manager to cancel an unpaid ({@code CONFIRMED})
     * reservation and free its seats.
     */
    @Transactional
    public ReservationCancellationResult cancelByManager(
            String reservationId,
            String rawReason
    ) {
        String validId = validateReservationId(reservationId);

        Reservation initial = reservationRepository.findById(validId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation not found with id: " + validId
                ));

        // Global lock order: Showtime FIRST, then Reservation
        Showtime showtime = showtimeRepository
                .findByIdForUpdate(initial.getShowtimeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Showtime not found with id: " + initial.getShowtimeId()
                ));

        Reservation reservation = reservationRepository.findByIdForUpdate(validId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation not found with id: " + validId
                ));

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            List<Integer> historySeats = loadHistorySeats(validId);
            return new ReservationCancellationResult(
                    validId,
                    "ACCEPTED",
                    ReservationStatus.CANCELLED,
                    reservation.getReason(),
                    historySeats,
                    reservation.getCancelledAt()
            );
        }

        if (reservation.getStatus() == ReservationStatus.PAID) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Paid reservations cannot be cancelled without a refund workflow"
            );
        }

        if (reservation.getStatus() == ReservationStatus.REJECTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rejected reservations cannot be cancelled"
            );
        }

        LocalDateTime now = LocalDateTime.now(clock);
        String cleanReason = sanitizeReason(rawReason, "Cancelled by cinema manager");
        return executeCancellation(reservation, showtime, cleanReason, now);
    }

    /**
     * Saves original seats to {@code reservation_seat_history} before deleting active
     * {@code reservation_seat} rows to free {@code uq_showtime_seat}, updates the
     * {@code Reservation} status, and publishes an {@code AFTER_COMMIT} catalog refresh event.
     */
    private ReservationCancellationResult executeCancellation(
            Reservation reservation,
            Showtime showtime,
            String cleanReason,
            LocalDateTime now
    ) {
        String reservationId = reservation.getId();

        // 1. Read active booked seats and make a sorted list
        List<ReservationSeat> activeSeats =
                reservationSeatRepository.findById_ReservationId(reservationId);

        List<Integer> releasedSeats = activeSeats.stream()
                .map(ReservationSeat::getSeatNumber)
                .sorted()
                .toList();

        // 2. Save original seat details in the reservation_seat_history table
        if (!activeSeats.isEmpty()) {
            List<ReservationSeatHistory> historyRows = activeSeats.stream()
                    .map(seat -> new ReservationSeatHistory(
                            reservationId,
                            showtime.getId(),
                            seat.getSeatNumber(),
                            now
                    ))
                    .toList();
            reservationSeatHistoryRepository.saveAllAndFlush(historyRows);

            // 3. Delete active seat rows to free uq_showtime_seat so others can book those seats
            reservationSeatRepository.deleteByReservationId(reservationId);
            reservationSeatRepository.flush();
        }

        // 4. Keep reservationId and totalAmount unchanged; update status, cancelledAt, and reason
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancelledAt(now);
        reservation.setReason(cleanReason);
        reservationRepository.saveAndFlush(reservation);

        // 5. Publish updated free seats to Kafka cinema.catalog after the transaction commits
        eventPublisher.publishEvent(new CatalogRefreshRequestedEvent(showtime.getId()));

        logger.info(
                "Reservation cancelled and seats released: id={}, showtimeId={}, seatCount={}",
                reservationId,
                showtime.getId(),
                releasedSeats.size()
        );

        return new ReservationCancellationResult(
                reservationId,
                "ACCEPTED",
                ReservationStatus.CANCELLED,
                cleanReason,
                releasedSeats,
                now
        );
    }

    private List<Integer> loadHistorySeats(String reservationId) {
        return reservationSeatHistoryRepository
                .findById_ReservationIdOrderById_SeatNumberAsc(reservationId)
                .stream()
                .map(ReservationSeatHistory::getSeatNumber)
                .toList();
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

    private String sanitizeReason(String rawReason, String defaultReason) {
        if (rawReason == null || rawReason.isBlank()) {
            return defaultReason;
        }
        String trimmed = rawReason.trim();
        return trimmed.length() > 200 ? trimmed.substring(0, 200) : trimmed;
    }
}
