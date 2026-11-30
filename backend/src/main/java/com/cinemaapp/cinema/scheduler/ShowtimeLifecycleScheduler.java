package com.cinemaapp.cinema.scheduler;

import com.cinemaapp.cinema.service.ShowtimeLifecycleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * නියමිත කාලාන්තරයකට වරක් (default: සෑම තත්පර 60කට වරක්) ක්‍රියාත්මක වී,
 * ආරම්භ වූ හෝ අවසන් වූ active showtimes ස්වයංක්‍රීයව deactivate කරන Spring Scheduler එකයි.
 *
 * <p>Backend restart වූ විට {@code initialDelayString} (default: තත්පර 5) අවසන් වූ වහාම
 * පළමු පරීක්ෂාව ක්‍රියාත්මක වන බැවින්, server නවතා තිබූ කාලයේදී කල් ඉකුත් වූ showtimes ද
 * ස්වයංක්‍රීයව deactivate වේ.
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
     * කාලය ඉකුත් වූ active showtimes සොයා එකින් එක ආරක්ෂිතව deactivate කරයි.
     *
     * <p>එක් showtime එකක දෝෂයක් ඇති වුවද catch කර log කරන බැවින් අනෙක් showtimes
     * හෝ සම්පූර්ණ Spring Boot application එක බිඳ වැටෙන්නේ නැත.
     *
     * @return මෙම වාරයේදී සාර්ථකව deactivate කළ showtimes ගණන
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
                // එක් showtime එකක් අසාර්ථක වුවත් අනෙක් showtimes දිගටම process කරයි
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
