package com.cinemaapp.cinema.scheduler;

import com.cinemaapp.cinema.auth.RefreshTokenCleanupService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Automatically removes expired refresh token sessions.
 *
 * Runs every hour by default.
 */
@Component
public class RefreshTokenCleanupScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    RefreshTokenCleanupScheduler.class
            );

    private final RefreshTokenCleanupService cleanupService;

    public RefreshTokenCleanupScheduler(
            RefreshTokenCleanupService cleanupService
    ) {
        this.cleanupService = cleanupService;
    }

    @Scheduled(
            fixedDelayString =
                    "${app.auth.refresh-token-cleanup-interval-ms:3600000}",

            initialDelayString =
                    "${app.auth.refresh-token-cleanup-initial-delay-ms:60000}"
    )
    public int purgeExpiredRefreshTokens() {

        try {

            int deletedCount =
                    cleanupService.cleanupExpiredRefreshTokens();

            if (deletedCount > 0) {

                logger.info(
                        "Refresh token cleanup completed: deletedCount={}",
                        deletedCount
                );
            }

            return deletedCount;

        } catch (Exception exception) {

            logger.warn(
                    "Refresh token cleanup failed ({})",
                    exception.getClass().getSimpleName()
            );

            return 0;
        }
    }
}