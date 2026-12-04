package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.repository.AuthChallengeRepository;
import com.cinemaapp.cinema.scheduler.AuthChallengeCleanupScheduler;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AuthChallengeCleanupService} and {@link AuthChallengeCleanupScheduler}
 * verifying the 7-day retention cutoff and fault-safe scheduled execution.
 */
class AuthChallengeCleanupServiceTest {

    @Test
    void deletesOnlyChallengesOlderThanSevenDaysRetentionCutoff() {
        AuthChallengeRepository repository = mock(AuthChallengeRepository.class);
        Instant now = Instant.parse("2026-12-10T12:00:00Z");
        Clock fixedClock = Clock.fixed(now, ZoneOffset.UTC);

        AuthChallengeCleanupService service = new AuthChallengeCleanupService(repository, fixedClock);
        Instant expectedCutoff = now.minus(Duration.ofDays(7));
        when(repository.deleteExpiredOrConsumedBefore(expectedCutoff)).thenReturn(4);

        int deleted = service.cleanupExpiredAndConsumedChallenges();

        assertEquals(4, deleted);
        verify(repository).deleteExpiredOrConsumedBefore(expectedCutoff);
    }

    @Test
    void schedulerHandlesDatabaseExceptionsWithoutCrashing() {
        AuthChallengeCleanupService service = mock(AuthChallengeCleanupService.class);
        when(service.cleanupExpiredAndConsumedChallenges())
                .thenThrow(new RuntimeException("Transient DB error"));

        AuthChallengeCleanupScheduler scheduler = new AuthChallengeCleanupScheduler(service);
        assertEquals(0, scheduler.purgeStaleAuthChallenges());
    }
}
