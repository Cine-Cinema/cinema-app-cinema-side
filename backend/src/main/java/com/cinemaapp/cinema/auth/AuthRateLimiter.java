package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.ratelimit.FixedWindowRateLimiter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.util.Locale;

/**
 * Applies fixed-window rate limits across all public authentication endpoints to prevent
 * brute-force password/OTP guessing, registration abuse, and email flooding.
 *
 * <p>Called by {@link com.cinemaapp.cinema.controller.AuthController} before invoking
 * {@link com.cinemaapp.cinema.service.AuthService}. Uses {@link FixedWindowRateLimiter}
 * and logs rate-limit rejections safely through {@link AuthAuditLogger}.
 */
@Service
public class AuthRateLimiter {

    private static final long FIFTEEN_MINUTES =
            15 * 60_000L;

    private static final int LOGIN_EMAIL_LIMIT = 5;

    private static final int LOGIN_IP_LIMIT = 30;

    private final Clock clock;

    private final AuthAuditLogger auditLogger;

    private final FixedWindowRateLimiter<String>
            refreshIpLimiter =

            new FixedWindowRateLimiter<>(
                    60,
                    FIFTEEN_MINUTES
            );

    private final FixedWindowRateLimiter<String>
            forgotPasswordEmailLimiter =
            new FixedWindowRateLimiter<>(
                    3,
                    FIFTEEN_MINUTES
            );

    private final FixedWindowRateLimiter<String>
            forgotPasswordIpLimiter =
            new FixedWindowRateLimiter<>(
                    10,
                    FIFTEEN_MINUTES
            );

    private final FixedWindowRateLimiter<String>
            resetPasswordIpLimiter =
            new FixedWindowRateLimiter<>(
                    20,
                    FIFTEEN_MINUTES
            );

    private final FixedWindowRateLimiter<String>
            registrationIpLimiter =
            new FixedWindowRateLimiter<>(5, 60 * 60_000L);

    private final FixedWindowRateLimiter<String>
            resendEmailLimiter =
            new FixedWindowRateLimiter<>(3, FIFTEEN_MINUTES);

    private final FixedWindowRateLimiter<String>
            resendIpLimiter =
            new FixedWindowRateLimiter<>(10, FIFTEEN_MINUTES);

    private final FixedWindowRateLimiter<String>
            verifyEmailIpLimiter =
            new FixedWindowRateLimiter<>(30, FIFTEEN_MINUTES);

    private final FixedWindowRateLimiter<String>
            verifyOtpIpLimiter =
            new FixedWindowRateLimiter<>(
                    30,
                    FIFTEEN_MINUTES
            );


    private final FixedWindowRateLimiter<String>
            loginEmailLimiter =

            new FixedWindowRateLimiter<>(

                    LOGIN_EMAIL_LIMIT,

                    FIFTEEN_MINUTES

            );


    private final FixedWindowRateLimiter<String>
            loginIpLimiter =

            new FixedWindowRateLimiter<>(

                    LOGIN_IP_LIMIT,

                    FIFTEEN_MINUTES

            );

    /**
     * Backward-compatible constructor used in unit tests without Spring wiring.
     */
    public AuthRateLimiter(Clock clock) {
        this(clock, new AuthAuditLogger());
    }

    /**
     * Primary Spring constructor injecting shared clock and audit logger.
     */
    @Autowired
    public AuthRateLimiter(Clock clock, AuthAuditLogger auditLogger) {
        this.clock = clock;
        this.auditLogger = auditLogger;
    }

    /**
     * Enforces login rate limits: max 30 requests per IP and 5 per normalized email in 15 minutes.
     */
    public void checkLogin(

            String email,

            String ipAddress

    ) {

        String normalizedEmail = normalizeEmail(email);

        long now = clock.millis();

        // Check IP limit first so attackers rotating email addresses cannot exhaust email buckets.
        boolean ipAllowed = loginIpLimiter.tryAcquire(
                ipAddress,
                now
        );

        if (!ipAllowed) {
            auditLogger.rateLimitExceeded("LOGIN", "IP");
            throw tooManyRequests("Too many login requests. Please try again later.");
        }

        // Check email limit so distributed requests targeting one account are still blocked.
        boolean emailAllowed = loginEmailLimiter.tryAcquire(
                normalizedEmail,
                now
        );

        if (!emailAllowed) {
            auditLogger.rateLimitExceeded("LOGIN", "EMAIL");
            throw tooManyRequests("Too many login requests. Please try again later.");
        }
    }

    /**
     * Enforces manager registration limit: max 5 requests per IP per hour.
     */
    public void checkRegistration(String ipAddress) {

        if (!registrationIpLimiter.tryAcquire(
                ipAddress,
                clock.millis()
        )) {

            auditLogger.rateLimitExceeded("REGISTRATION", "IP");
            throw tooManyRequests("Too many registration requests");
        }
    }

    /**
     * Enforces resend-verification limits: max 10 per IP and 3 per email in 15 minutes.
     */
    public void checkResendVerification(
            String email,
            String ipAddress
    ) {

        String normalizedEmail = normalizeEmail(email);

        long now = clock.millis();

        if (!resendIpLimiter.tryAcquire(ipAddress, now)) {
            auditLogger.rateLimitExceeded("RESEND_VERIFICATION", "IP");
            throw tooManyRequests("Too many verification email requests");
        }

        if (!resendEmailLimiter.tryAcquire(normalizedEmail, now)) {
            auditLogger.rateLimitExceeded("RESEND_VERIFICATION", "EMAIL");
            throw tooManyRequests("Too many verification email requests");
        }
    }

    /**
     * Enforces Step 2 OTP submission limit: max 30 attempts per IP in 15 minutes.
     */
    public void checkVerifyOtp(String ipAddress) {

        boolean allowed =
                verifyOtpIpLimiter.tryAcquire(
                        ipAddress,
                        clock.millis()
                );

        if (!allowed) {
            auditLogger.rateLimitExceeded("VERIFY_OTP", "IP");
            throw tooManyRequests("Too many OTP verification requests. Please try again later.");
        }
    }

    /**
     * Enforces password-recovery limits: max 10 per IP and 3 per email in 15 minutes.
     */
    public void checkForgotPassword(
            String email,
            String ipAddress
    ) {

        String normalizedEmail = normalizeEmail(email);

        long now = clock.millis();

        if (!forgotPasswordIpLimiter.tryAcquire(ipAddress, now)) {
            auditLogger.rateLimitExceeded("FORGOT_PASSWORD", "IP");
            throw tooManyRequests("Too many password recovery requests. Please try again later.");
        }

        if (!forgotPasswordEmailLimiter.tryAcquire(normalizedEmail, now)) {
            auditLogger.rateLimitExceeded("FORGOT_PASSWORD", "EMAIL");
            throw tooManyRequests("Too many password recovery requests. Please try again later.");
        }
    }

    /**
     * Enforces password-reset submission limit: max 20 requests per IP in 15 minutes.
     */
    public void checkResetPassword(String ipAddress) {

        boolean allowed =
                resetPasswordIpLimiter.tryAcquire(
                        ipAddress,
                        clock.millis()
                );

        if (!allowed) {
            auditLogger.rateLimitExceeded("RESET_PASSWORD", "IP");
            throw tooManyRequests("Too many password reset requests. Please try again later.");
        }
    }

    /**
     * Enforces email-verification link submission limit: max 30 requests per IP in 15 minutes.
     */
    public void checkVerifyEmail(String ipAddress) {

        if (!verifyEmailIpLimiter.tryAcquire(
                ipAddress,
                clock.millis()
        )) {
            auditLogger.rateLimitExceeded("VERIFY_EMAIL", "IP");
            throw tooManyRequests("Too many email verification requests");
        }
    }

    public void checkRefresh(String ipAddress) {

        boolean allowed =
                refreshIpLimiter.tryAcquire(
                        ipAddress,
                        clock.millis()
                );

        if (!allowed) {

            auditLogger.rateLimitExceeded(
                    "REFRESH",
                    "IP"
            );

            throw tooManyRequests(
                    "Too many refresh requests. Please try again later."
            );
        }
    }

    private String normalizeEmail(String email) {
        return email == null
                ? ""
                : email.trim().toLowerCase(Locale.ROOT);
    }

    private ResponseStatusException tooManyRequests(String message) {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
