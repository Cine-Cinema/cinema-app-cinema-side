package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.ratelimit.FixedWindowRateLimiter;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.util.Locale;

@Service
public class AuthRateLimiter {

    private static final long FIFTEEN_MINUTES =
            15 * 60_000L;

    private static final int LOGIN_EMAIL_LIMIT = 5;

    private static final int LOGIN_IP_LIMIT = 30;

    private final Clock clock;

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


    public AuthRateLimiter(Clock clock) {

        this.clock = clock;
    }


    public void checkLogin(

            String email,

            String ipAddress

    ) {

        // 1. Normalize email.

        String normalizedEmail = email
                .trim()
                .toLowerCase(Locale.ROOT);


        // 2. Get the current time.

        long now = clock.millis();


        // 3. Check the IP limit.

        boolean ipAllowed = loginIpLimiter.tryAcquire(

                ipAddress,

                now

        );


        // 4. Check the email limit.

        boolean emailAllowed = ipAllowed &&
                loginEmailLimiter.tryAcquire(

                        normalizedEmail,

                        now

                );


        // 5. Reject excessive login requests.

        if (!ipAllowed || !emailAllowed) {

            throw new ResponseStatusException(

                    HttpStatus.TOO_MANY_REQUESTS,

                    "Too many login requests. " +
                            "Please try again later."

            );
        }
    }



    public void checkRegistration(String ipAddress) {

        if (!registrationIpLimiter.tryAcquire(
                ipAddress,
                clock.millis()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many registration requests"
            );
        }
    }


    public void checkResendVerification(
            String email,
            String ipAddress
    ) {

        String normalizedEmail = email
                .trim()
                .toLowerCase(Locale.ROOT);

        long now = clock.millis();

        boolean allowed =
                resendIpLimiter.tryAcquire(ipAddress, now)
                        &&
                        resendEmailLimiter.tryAcquire(
                                normalizedEmail,
                                now
                        );

        if (!allowed) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification email requests"
            );
        }
    }

    public void checkVerifyOtp(String ipAddress) {

        boolean allowed =
                verifyOtpIpLimiter.tryAcquire(
                        ipAddress,
                        clock.millis()
                );

        if (!allowed) {

            throw new ResponseStatusException(

                    HttpStatus.TOO_MANY_REQUESTS,

                    "Too many OTP verification requests. " +
                            "Please try again later."
            );
        }
    }

    public void checkForgotPassword(
            String email,
            String ipAddress
    ) {

        String normalizedEmail = email
                .trim()
                .toLowerCase(Locale.ROOT);

        long now = clock.millis();

        boolean allowed =
                forgotPasswordIpLimiter.tryAcquire(
                        ipAddress,
                        now
                )
                        &&
                        forgotPasswordEmailLimiter.tryAcquire(
                                normalizedEmail,
                                now
                        );

        if (!allowed) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many password recovery requests. " +
                            "Please try again later."
            );
        }
    }


    public void checkResetPassword(String ipAddress) {

        boolean allowed =
                resetPasswordIpLimiter.tryAcquire(
                        ipAddress,
                        clock.millis()
                );

        if (!allowed) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many password reset requests. " +
                            "Please try again later."
            );
        }
    }


    public void checkVerifyEmail(String ipAddress) {

        if (!verifyEmailIpLimiter.tryAcquire(
                ipAddress,
                clock.millis()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many email verification requests"
            );
        }
    }
}