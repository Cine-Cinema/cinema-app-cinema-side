package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.repository.AuthChallengeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Removes old expired or already-consumed {@code auth_challenge} rows from PostgreSQL.
 *
 * <p>Called periodically by {@link com.cinemaapp.cinema.scheduler.AuthChallengeCleanupScheduler}.
 *
 * <p>Retention policy: challenges are kept for {@value #RETENTION_DAYS} days after consumption
 * (if consumed) or after expiration (if never consumed). Active challenges are never deleted.
 */
@Service
public class AuthChallengeCleanupService {

    /** Number of days expired or consumed challenges are retained for short-term troubleshooting. */
    public static final long RETENTION_DAYS = 7L;

    /** Retention duration derived from {@link #RETENTION_DAYS}. */
    public static final Duration RETENTION_PERIOD = Duration.ofDays(RETENTION_DAYS);

    private final AuthChallengeRepository challengeRepository;
    private final Clock clock;

    public AuthChallengeCleanupService(
            AuthChallengeRepository challengeRepository,
            Clock clock
    ) {
        this.challengeRepository = challengeRepository;
        this.clock = clock;
    }

    /**
     * Deletes expired or consumed authentication challenges older than 7 days.
     *
     * <p>Runs inside a database transaction so the bulk {@code DELETE} executes atomically.
     *
     * @return number of removed challenge rows
     */
    @Transactional
    public int cleanupExpiredAndConsumedChallenges() {
        Instant cutoff = clock.instant().minus(RETENTION_PERIOD);
        return challengeRepository.deleteExpiredOrConsumedBefore(cutoff);
    }
}
