package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.scheduler.RefreshTokenCleanupScheduler;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class RefreshTokenCleanupServiceTest {

    @Test
    void deletesExpiredRefreshTokenSessions() {

        JdbcTemplate jdbc = mock(JdbcTemplate.class);

        Instant now =
                Instant.parse("2026-12-07T12:00:00Z");

        Clock fixedClock =
                Clock.fixed(now, ZoneOffset.UTC);

        RefreshTokenCleanupService service =
                new RefreshTokenCleanupService(
                        jdbc,
                        fixedClock
                );

        String sql = """
                DELETE FROM refresh_token_session
                WHERE expires_at <= ?
                """;

        when(jdbc.update(
                sql,
                Timestamp.from(now)
        )).thenReturn(4);

        int deleted =
                service.cleanupExpiredRefreshTokens();

        assertEquals(4, deleted);

        verify(jdbc).update(
                sql,
                Timestamp.from(now)
        );
    }

    @Test
    void schedulerReturnsDeletedSessionCount() {

        RefreshTokenCleanupService service =
                mock(RefreshTokenCleanupService.class);

        when(service.cleanupExpiredRefreshTokens())
                .thenReturn(3);

        RefreshTokenCleanupScheduler scheduler =
                new RefreshTokenCleanupScheduler(service);

        assertEquals(
                3,
                scheduler.purgeExpiredRefreshTokens()
        );

        verify(service)
                .cleanupExpiredRefreshTokens();
    }

    @Test
    void schedulerHandlesDatabaseExceptions() {

        RefreshTokenCleanupService service =
                mock(RefreshTokenCleanupService.class);

        when(service.cleanupExpiredRefreshTokens())
                .thenThrow(
                        new RuntimeException("Database error")
                );

        RefreshTokenCleanupScheduler scheduler =
                new RefreshTokenCleanupScheduler(service);

        assertEquals(
                0,
                scheduler.purgeExpiredRefreshTokens()
        );
    }
}