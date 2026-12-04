package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.entity.AuthChallenge;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import com.cinemaapp.cinema.repository.AuthChallengeRepository;
import com.cinemaapp.cinema.repository.CinemaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit and concurrency tests for {@link AuthChallengeService} using a real
 * {@link AuthTokenService} (HMAC-SHA256) to verify single-use consumption, expiration,
 * 5-attempt lockout persistence, challenge invalidation, and thread-safe locking.
 */
class AuthChallengeServiceTest {

    private AuthChallengeRepository challengeRepository;
    private CinemaRepository cinemaRepository;
    private AuthTokenService tokenService;
    private AtomicReference<Instant> clockRef;
    private AuthChallengeService challengeService;
    private Cinema verifiedCinema;

    @BeforeEach
    void setUp() {
        challengeRepository = mock(AuthChallengeRepository.class);
        cinemaRepository = mock(CinemaRepository.class);
        tokenService = new AuthTokenService("ab".repeat(32));
        clockRef = new AtomicReference<>(Instant.parse("2026-12-04T10:00:00Z"));
        Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return clockRef.get();
            }
        };

        challengeService = new AuthChallengeService(
                challengeRepository,
                cinemaRepository,
                tokenService,
                mutableClock
        );

        verifiedCinema = new Cinema();
        ReflectionTestUtils.setField(verifiedCinema, "id", 1L);
        verifiedCinema.setEmail("manager@example.com");
        verifiedCinema.setEmailVerified(true);
        verifiedCinema.setAuthVersion(0L);
    }

    @Test
    void issueInvalidatesPreviousChallengesAndStoresHmacDigestNotRawSecret() {
        when(cinemaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(verifiedCinema));
        AtomicReference<AuthChallenge> savedChallenge = new AtomicReference<>();
        when(challengeRepository.save(any(AuthChallenge.class))).thenAnswer(inv -> {
            AuthChallenge c = inv.getArgument(0);
            savedChallenge.set(c);
            return c;
        });

        AuthChallengeService.IssuedChallenge issued = challengeService.issue(
                1L, "manager@example.com", 0L, AuthChallengePurpose.LOGIN_OTP
        );

        verify(challengeRepository).invalidatePreviousChallenges(
                1L, AuthChallengePurpose.LOGIN_OTP, clockRef.get()
        );
        AuthChallenge stored = savedChallenge.get();
        assertNotNull(stored);
        assertNotEquals(issued.secret(), stored.getSecretDigest());
        assertTrue(tokenService.matches(
                issued.challengeId(), AuthChallengePurpose.LOGIN_OTP, issued.secret(), stored.getSecretDigest()
        ));
    }

    @Test
    void fiveFailedAttemptsPersistAndLockOutSixthEvenWithCorrectOtp() {
        UUID challengeId = UUID.randomUUID();
        String correctOtp = "048291";
        AuthChallenge challenge = newChallenge(challengeId, AuthChallengePurpose.LOGIN_OTP, correctOtp);

        when(challengeRepository.findCinemaIdByChallengeId(challengeId)).thenReturn(Optional.of(1L));
        when(cinemaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(verifiedCinema));
        when(challengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(challenge));

        for (int attempt = 1; attempt <= 5; attempt++) {
            AuthChallengeService.VerificationResult wrongResult = challengeService.consume(
                    challengeId, AuthChallengePurpose.LOGIN_OTP, "999999", c -> {}
            );
            assertFalse(wrongResult.verified());
            assertEquals(attempt, challenge.getFailedAttempts());
            assertFalse(challenge.isConsumed());
        }

        // 6th attempt must be rejected even with the correct OTP!
        AuthChallengeService.VerificationResult lockedResult = challengeService.consume(
                challengeId, AuthChallengePurpose.LOGIN_OTP, correctOtp, c -> {}
        );
        assertFalse(lockedResult.verified());
        assertEquals(5, challenge.getFailedAttempts());
        assertFalse(challenge.isConsumed());
    }

    @Test
    void expiredChallengeAndReusedChallengeAreRejected() {
        UUID challengeId = UUID.randomUUID();
        String otp = "123456";
        AuthChallenge challenge = newChallenge(challengeId, AuthChallengePurpose.LOGIN_OTP, otp);

        when(challengeRepository.findCinemaIdByChallengeId(challengeId)).thenReturn(Optional.of(1L));
        when(cinemaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(verifiedCinema));
        when(challengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(challenge));

        // 1. Move clock exactly to expiration boundary -> rejected
        clockRef.set(challenge.getExpiresAt());
        assertFalse(challengeService.consume(
                challengeId, AuthChallengePurpose.LOGIN_OTP, otp, c -> {}
        ).verified());

        // 2. Restore valid time -> succeeds once, replay fails
        clockRef.set(challenge.getCreatedAt().plusSeconds(30));
        assertTrue(challengeService.consume(
                challengeId, AuthChallengePurpose.LOGIN_OTP, otp, c -> {}
        ).verified());
        assertTrue(challenge.isConsumed());

        assertFalse(challengeService.consume(
                challengeId, AuthChallengePurpose.LOGIN_OTP, otp, c -> {}
        ).verified());
    }

    @Test
    void passwordResetConsumeInvalidatesAllOtherChallenges() {
        UUID challengeId = UUID.randomUUID();
        String resetToken = tokenService.generateSecret(AuthChallengePurpose.RESET_PASSWORD);
        AuthChallenge challenge = newChallenge(challengeId, AuthChallengePurpose.RESET_PASSWORD, resetToken);

        when(challengeRepository.findCinemaIdByChallengeId(challengeId)).thenReturn(Optional.of(1L));
        when(cinemaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(verifiedCinema));
        when(challengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(challenge));

        AuthChallengeService.VerificationResult res = challengeService.consume(
                challengeId,
                AuthChallengePurpose.RESET_PASSWORD,
                resetToken,
                cinema -> cinema.setAuthVersion(cinema.getAuthVersion() + 1)
        );

        assertTrue(res.verified());
        assertEquals(1L, res.authVersion());
        verify(challengeRepository).invalidateAllChallenges(1L, clockRef.get());
    }

    @Test
    void concurrentConsumptionPermitsAtMostOneWinner() throws Exception {
        UUID challengeId = UUID.randomUUID();
        String otp = "004321";
        AuthChallenge sharedChallenge = newChallenge(challengeId, AuthChallengePurpose.LOGIN_OTP, otp);

        // Simulate PostgreSQL FOR UPDATE row lock serializing concurrent transactions.
        ReentrantLock rowLock = new ReentrantLock();
        when(challengeRepository.findCinemaIdByChallengeId(challengeId)).thenReturn(Optional.of(1L));
        when(cinemaRepository.findByIdForUpdate(1L)).thenAnswer(inv -> {
            rowLock.lock();
            return Optional.of(verifiedCinema);
        });
        when(challengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(sharedChallenge));

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        try {
            List<Callable<Boolean>> tasks = java.util.stream.IntStream.range(0, threads)
                    .mapToObj(i -> (Callable<Boolean>) () -> {
                        startGate.await();
                        try {
                            return challengeService.consume(
                                    challengeId, AuthChallengePurpose.LOGIN_OTP, otp, c -> {}
                            ).verified();
                        } finally {
                            if (rowLock.isHeldByCurrentThread()) {
                                rowLock.unlock();
                            }
                        }
                    })
                    .toList();

            startGate.countDown();
            List<Future<Boolean>> futures = pool.invokeAll(tasks);

            int winners = 0;
            for (Future<Boolean> future : futures) {
                if (future.get()) winners++;
            }
            assertEquals(1, winners);
            assertTrue(sharedChallenge.isConsumed());
        } finally {
            pool.shutdownNow();
        }
    }

    private AuthChallenge newChallenge(UUID id, AuthChallengePurpose purpose, String rawSecret) {
        Instant created = clockRef.get();
        Instant expires = created.plus(purpose.getValidity());
        String digest = tokenService.digest(id, purpose, rawSecret);
        return new AuthChallenge(
                id,
                1L,
                purpose,
                "manager@example.com",
                digest,
                0L,
                created,
                expires
        );
    }
}
