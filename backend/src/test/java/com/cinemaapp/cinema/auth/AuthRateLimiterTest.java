package com.cinemaapp.cinema.auth;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class AuthRateLimiterTest {

    private AuthRateLimiter newLimiter() {

        return new AuthRateLimiter(

                Clock.fixed(

                        Instant.parse(
                                "2026-01-01T10:00:00Z"
                        ),

                        ZoneOffset.UTC

                )
        );
    }


    @Test
    void allowsFiveLoginRequestsAndBlocksSixth() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 0; i < 5; i++) {

            assertDoesNotThrow(() ->

                    limiter.checkLogin(

                            "manager@example.com",

                            "127.0.0.1"

                    )
            );
        }

        ResponseStatusException exception =

                assertThrows(

                        ResponseStatusException.class,

                        () -> limiter.checkLogin(

                                "manager@example.com",

                                "127.0.0.1"

                        )
                );

        assertEquals(

                HttpStatus.TOO_MANY_REQUESTS,

                exception.getStatusCode()

        );
    }


    @Test
    void normalizesEmailAddresses() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 0; i < 5; i++) {

            limiter.checkLogin(

                    "MANAGER@example.com",

                    "127.0.0.1"

            );
        }

        assertThrows(

                ResponseStatusException.class,

                () -> limiter.checkLogin(

                        "manager@example.com",

                        "127.0.0.1"

                )
        );
    }


    @Test
    void emailLimitAppliesAcrossDifferentIpAddresses() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 1; i <= 5; i++) {

            limiter.checkLogin(

                    "manager@example.com",

                    "192.0.2." + i

            );
        }

        assertThrows(

                ResponseStatusException.class,

                () -> limiter.checkLogin(

                        "manager@example.com",

                        "192.0.2.10"

                )
        );
    }


    @Test
    void ipLimitAppliesAcrossDifferentEmails() {

        AuthRateLimiter limiter = newLimiter();

        for (int i = 0; i < 30; i++) {

            limiter.checkLogin(

                    "manager" + i + "@example.com",

                    "127.0.0.1"

            );
        }

        assertThrows(

                ResponseStatusException.class,

                () -> limiter.checkLogin(

                        "another@example.com",

                        "127.0.0.1"

                )
        );
    }
}