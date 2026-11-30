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
 * ගෙවා නොමැති ({@code CONFIRMED}) bookings ආරක්ෂිතව අවලංගු කර ({@code CANCELLED}),
 * {@code reservation_seat} වගුවේ {@code uq_showtime_seat} constraint එක නිදහස් කිරීම හා
 * {@code reservation_seat_history} වගුවේ මුල් ආසන ඉතිහාසය රඳවා ගැනීම සිදු කරන Service පන්තියයි.
 *
 * <p>Deadlock වැළැක්වීමේ නීතිය: සෑම write මෙහෙයුමකදීම පළමුව {@code Showtime} row lock
 * ({@code findByIdForUpdate}) ලබාගෙන, දෙවනුව {@code Reservation} row lock ලබාගනී.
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

    /** Default Asia/Colombo clock භාවිතා කරන convenience constructor එක. */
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
     * Customer-initiated cancellation (Fan backend හරහා Kafka හෝ Dev API මඟින් එවනු ලබයි).
     *
     * <p>වලංගු කොන්දේසි:
     * <ol>
     *   <li>Reservation එක {@code customerId} හිමිකරුටම අයත් විය යුතුය.</li>
     *   <li>Showtime එක තවම ආරම්භ වී නොතිබිය යුතුය ({@code now < showtimeStart}).</li>
     *   <li>තත්ත්වය {@code CONFIRMED} විය යුතුය ({@code PAID} හෝ {@code REJECTED} අවලංගු කළ නොහැක).</li>
     *   <li>දැනටමත් {@code CANCELLED} නම් idempotent ලෙස ප්‍රතිචාර දක්වයි.</li>
     * </ol>
     *
     * <p>Booking confirm වීමට පෙර CANCEL පණිවිඩයක් ආවොත්, ව්‍යාජ REJECTED row එකක් database හි
     * save නොකරයි (එවිට පසුව එන CREATE පණිවිඩය අවහිර නොවේ).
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

        // 1. Non-locking lookup මඟින් showtimeId සොයාගනී (booking confirm වීමට පෙර CANCEL ආවොත් check කරයි)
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

        // 2. Global lock order: Showtime FIRST, then Reservation (deadlock වැළැක්වීමට)
        Showtime showtime = showtimeRepository
                .findByIdForUpdate(initialLookup.get().getShowtimeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Showtime not found with id: " + initialLookup.get().getShowtimeId()
                ));

        Reservation reservation = reservationRepository.findByIdForUpdate(validId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reservation not found with id: " + validId
                ));

        // 3. Ownership check (වෙනත් Fan කෙනෙකුගේ booking එකක් අවලංගු කිරීම වළක්වයි)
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

        // 5. PAID හෝ REJECTED bookings සරල customer flow එකෙන් cancel කිරීම වළක්වයි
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

        // 6. Screening ආරම්භ වූ පසු customer cancellation වළක්වයි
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
     * Authenticated Cinema Manager විසින් ගෙවා නොමැති ({@code CONFIRMED}) reservation එකක්
     * අවලංගු කර ආසන නිදහස් කිරීමට භාවිතා කරයි.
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
     * Active {@code reservation_seat} පේළි මකා {@code uq_showtime_seat} නිදහස් කිරීමට පෙර
     * {@code reservation_seat_history} වගුවේ මුල් ආසන සුරැක, {@code Reservation} status
     * යාවත්කාලීන කර {@code AFTER_COMMIT} catalog refresh event එකක් publish කරයි.
     */
    private ReservationCancellationResult executeCancellation(
            Reservation reservation,
            Showtime showtime,
            String cleanReason,
            LocalDateTime now
    ) {
        String reservationId = reservation.getId();

        // 1. Active seat allocations කියවා sorted ලැයිස්තුව සාදයි
        List<ReservationSeat> activeSeats =
                reservationSeatRepository.findById_ReservationId(reservationId);

        List<Integer> releasedSeats = activeSeats.stream()
                .map(ReservationSeat::getSeatNumber)
                .sorted()
                .toList();

        // 2. මුල් ආසන විස්තර reservation_seat_history වගුවේ ආරක්ෂා කරයි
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

            // 3. Active seat allocations මකා uq_showtime_seat නිදහස් කරයි (වෙනත් අයෙකුට නැවත book කළ හැක)
            reservationSeatRepository.deleteByReservationId(reservationId);
            reservationSeatRepository.flush();
        }

        // 4. මුල් reservationId සහ totalAmount එලෙසම තබා status, cancelledAt, reason යාවත්කාලීන කරයි
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancelledAt(now);
        reservation.setReason(cleanReason);
        reservationRepository.saveAndFlush(reservation);

        // 5. Transaction commit වූ පසු Kafka cinema.catalog හි නව available seats ප්‍රකාශයට පත් කරයි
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
