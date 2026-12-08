package com.cinemaapp.cinema.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;

/**
 * Removes expired refresh token sessions from PostgreSQL.
 *
 * Active refresh token sessions are never deleted.
 */
@Service
public class RefreshTokenCleanupService {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public RefreshTokenCleanupService(
            JdbcTemplate jdbc,
            Clock clock
    ) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * Deletes refresh token sessions that have expired.
     *
     * @return number of deleted sessions
     */
    @Transactional
    public int cleanupExpiredRefreshTokens() {

        Instant now = clock.instant();

        return jdbc.update("""
                DELETE FROM refresh_token_session
                WHERE expires_at <= ?
                """,
                Timestamp.from(now)
        );
    }
}