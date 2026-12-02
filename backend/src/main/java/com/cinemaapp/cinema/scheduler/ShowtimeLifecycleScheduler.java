package com.cinemaapp.cinema.scheduler;

import com.cinemaapp.cinema.service.ShowtimeLifecycleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Spring Scheduler that runs on a fixed timer (default: every 60 seconds) and
 * automatically turns off active showtimes that have started or finished.
 *
 * <p>When the backend restarts, the first check runs right after
 * {@code initialDelayString} (default: 5 seconds), so showtimes that expired while the
 * server was stopped are also turned off automatically.
 */
@Component
public class ShowtimeLifecycleScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(ShowtimeLifecycleScheduler.class);

    private final ShowtimeLifecycleService showtimeLifecycleService;

    public ShowtimeLifecycleScheduler(ShowtimeLifecycleService showtimeLifecycleService) {
        this.showtimeLifecycleService = showtimeLifecycleService;
    }

    /**
     * Finds expired active showtimes and safely turns each one off.
     *
     * <p>If one showtime fails, the error is caught and logged so other showtimes
     * and the rest of the Spring Boot application keep running.
     *
     * @return number of showtimes turned off in this run
     */
    @Scheduled(
            fixedDelayString = "${app.showtime.lifecycle-check-interval-ms:60000}",
            initialDelayString = "${app.showtime.lifecycle-initial-delay-ms:5000}"
    )
    public int deactivateExpiredShowtimes() {
        List<Long> expiredIds;
        try {
            expiredIds = showtimeLifecycleService.findExpiredActiveShowtimeIds();
        } catch (Exception exception) {
            logger.error("Failed to query expired active showtimes", exception);
            return 0;
        }

        if (expiredIds.isEmpty()) {
            return 0;
        }

        int deactivatedCount = 0;
        for (Long showtimeId : expiredIds) {
            try {
                if (showtimeLifecycleService.deactivateShowtimeIfExpired(showtimeId)) {
                    deactivatedCount++;
                }
            } catch (Exception exception) {
                // Keep processing the rest even if one showtime fails
                logger.error(
                        "Failed to automatically deactivate expired showtime id={}",
                        showtimeId,
                        exception
                );
            }
        }

        if (deactivatedCount > 0) {
            logger.info(
                    "Showtime lifecycle sweep completed: deactivatedCount={}",
                    deactivatedCount
            );
        }

        return deactivatedCount;
    }
}
