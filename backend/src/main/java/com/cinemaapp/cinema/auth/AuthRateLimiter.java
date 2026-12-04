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
}