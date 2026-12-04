package com.cinemaapp.cinema.scheduler;

import com.cinemaapp.cinema.auth.AuthChallengeCleanupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled job that periodically purges expired and consumed authentication challenges
 * older than the configured 7-day retention window.
 *
 * <p>Controlled by {@link com.cinemaapp.cinema.config.SchedulingConfig} so tests can disable
 * background timers with {@code app.scheduling.enabled=false}.
 */
@Component
public class AuthChallengeCleanupScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(AuthChallengeCleanupScheduler.class);

    private final AuthChallengeCleanupService cleanupService;

    public AuthChallengeCleanupScheduler(AuthChallengeCleanupService cleanupService) {
        this.cleanupService = cleanupService;
    }

    /**
     * Runs on a fixed delay (default: once per hour, starting 60 seconds after startup)
     * to remove stale {@code auth_challenge} rows without touching active challenges.
     *
     * @return number of deleted challenge rows (or 0 if cleanup failed or nothing matched)
     */
    @Scheduled(
            fixedDelayString = "${app.auth.challenge-cleanup-interval-ms:3600000}",
            initialDelayString = "${app.auth.challenge-cleanup-initial-delay-ms:60000}"
    )
    public int purgeStaleAuthChallenges() {
        try {
            int deletedCount = cleanupService.cleanupExpiredAndConsumedChallenges();
            if (deletedCount > 0) {
                logger.info(
                        "Auth challenge cleanup completed: deletedCount={}",
                        deletedCount
                );
            }
            return deletedCount;
        } catch (Exception exception) {
            // Keep the scheduler and application alive if a temporary database error occurs.
            logger.warn(
                    "Auth challenge cleanup failed ({})",
                    exception.getClass().getSimpleName()
            );
            return 0;
        }
    }
}
