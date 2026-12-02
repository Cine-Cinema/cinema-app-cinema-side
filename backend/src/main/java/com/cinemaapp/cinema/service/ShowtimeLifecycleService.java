package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.repository.ShowtimeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Service that automatically turns off expired {@code active = true} showtimes
 * (once their start time has arrived or passed) and updates the Kafka catalog snapshot.
 *
 * <p>Because the scheduler calls this service through Spring's proxy, each showtime is turned
 * off in its own {@code @Transactional} transaction and sent to Kafka after commit by
 * {@code CatalogAfterCommitListener}.
 */
@Service
public class ShowtimeLifecycleService {

    private static final Logger logger =
            LoggerFactory.getLogger(ShowtimeLifecycleService.class);

    private final ShowtimeRepository showtimeRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** Backward-compatible constructor that uses the default Asia/Colombo clock. */
    public ShowtimeLifecycleService(
            ShowtimeRepository showtimeRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this(
                showtimeRepository,
                eventPublisher,
                Clock.system(TimeConfig.CINEMA_TIME_ZONE)
        );
    }

    @Autowired
    public ShowtimeLifecycleService(
            ShowtimeRepository showtimeRepository,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.showtimeRepository = showtimeRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Finds IDs of showtimes that are still {@code active = true} even though booking time
     * has ended ({@code currentTime >= showtimeStart}).
     *
     * <p>Does not read or update rows that are already {@code active = false}.
     */
    @Transactional(readOnly = true)
    public List<Long> findExpiredActiveShowtimeIds() {
        LocalDateTime now = LocalDateTime.now(clock);

        return showtimeRepository.findByActiveTrue()
                .stream()
                .filter(showtime -> {
                    LocalDateTime start = LocalDateTime.of(
                            showtime.getShowDate(),
                            showtime.getShowTime()
                    );
                    // Deactivate if currentTime is at or after showtimeStart (already started or ended)
                    return !now.isBefore(start);
                })
                .map(Showtime::getId)
                .toList();
    }

    /**
     * Acquires a pessimistic lock on one showtime and sets {@code active = false} only if
     * it is still {@code active = true} and {@code currentTime >= showtimeStart}.
     *
     * <p>Does not change any other field (price, showDate, showTime, totalSeats).
     * Publishes {@link CatalogRefreshRequestedEvent} after commit.
     *
     * @param showtimeId showtime ID to check
     * @return {@code true} if it was deactivated; otherwise {@code false}
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean deactivateShowtimeIfExpired(Long showtimeId) {
        if (showtimeId == null) {
            return false;
        }

        Optional<Showtime> optionalShowtime =
                showtimeRepository.findByIdForUpdate(showtimeId);

        if (optionalShowtime.isEmpty()) {
            return false;
        }

        Showtime showtime = optionalShowtime.get();

        // Skip updating if it is already inactive
        if (!showtime.isActive()) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime start = LocalDateTime.of(
                showtime.getShowDate(),
                showtime.getShowTime()
        );

        // Stop if a manager moved the showtime to a future time before we got the lock
        if (now.isBefore(start)) {
            return false;
        }

        showtime.setActive(false);
        showtimeRepository.saveAndFlush(showtime);

        // Sent to cinema.catalog via CatalogAfterCommitListener after the transaction commits
        eventPublisher.publishEvent(new CatalogRefreshRequestedEvent(showtime.getId()));

        logger.info("Automatically deactivated expired showtime: id={}", showtime.getId());
        return true;
    }
}
