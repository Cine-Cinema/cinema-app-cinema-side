package com.cinemaapp.cinema.auth;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link AuthRateLimiter} verifying fixed-window limits across login,
 * registration, email verification, resend verification, OTP verification, forgot password,
 * and password reset endpoints.
 */
class AuthRateLimiterTest {

    private AuthRateLimiter newLimiter() {

        return new AuthRateLimiter(
                Clock.fixed(
                        Instant.parse("2026-01-01T10:00:00Z"),
                        ZoneOffset.UTC
                )
        );
    }

    @Test
    void allowsFiveLoginRequestsAndBlocksSixth() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() ->
                    limiter.checkLogin("manager@example.com", "127.0.0.1")
            );
        }

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> limiter.checkLogin("manager@example.com", "127.0.0.1")
        );

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
    }

    @Test
    void normalizesEmailAddresses() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 0; i < 5; i++) {
            limiter.checkLogin("MANAGER@example.com", "127.0.0.1");
        }

        assertThrows(
                ResponseStatusException.class,
                () -> limiter.checkLogin("manager@example.com", "127.0.0.1")
        );
    }

    @Test
    void emailLimitAppliesAcrossDifferentIpAddresses() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 1; i <= 5; i++) {
            limiter.checkLogin("manager@example.com", "192.0.2." + i);
        }

        assertThrows(
                ResponseStatusException.class,
                () -> limiter.checkLogin("manager@example.com", "192.0.2.10")
        );
    }

    @Test
    void ipLimitAppliesAcrossDifferentEmails() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 0; i < 30; i++) {
            limiter.checkLogin("manager" + i + "@example.com", "127.0.0.1");
        }

        assertThrows(
                ResponseStatusException.class,
                () -> limiter.checkLogin("another@example.com", "127.0.0.1")
        );
    }

    @Test
    void enforcesLimitsOnRegistrationForgotResendAndVerificationEndpoints() {
        AuthRateLimiter limiter = newLimiter();

        // Registration: 5 per IP per hour
        for (int i = 0; i < 5; i++) {
            limiter.checkRegistration("10.0.0.1");
        }
        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> limiter.checkRegistration("10.0.0.1")).getStatusCode()
        );

        // Forgot password & resend verification: 3 per email per 15 min
        for (int i = 0; i < 3; i++) {
            limiter.checkForgotPassword("mgr@example.com", "10.0.0." + i);
            limiter.checkResendVerification("mgr@example.com", "10.0.1." + i);
        }
        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> limiter.checkForgotPassword("mgr@example.com", "10.0.0.9")).getStatusCode()
        );
        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> limiter.checkResendVerification("mgr@example.com", "10.0.1.9")).getStatusCode()
        );

        // Verify OTP, Reset Password, Verify Email IP buckets
        for (int i = 0; i < 30; i++) {
            limiter.checkVerifyOtp("10.0.2.1");
            limiter.checkVerifyEmail("10.0.2.1");
        }
        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> limiter.checkVerifyOtp("10.0.2.1")).getStatusCode()
        );
        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> limiter.checkVerifyEmail("10.0.2.1")).getStatusCode()
        );

        for (int i = 0; i < 20; i++) {
            limiter.checkResetPassword("10.0.3.1");
        }
        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> limiter.checkResetPassword("10.0.3.1")).getStatusCode()
        );
    }
}
