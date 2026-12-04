package com.cinemaapp.cinema.chatbot;

import com.cinemaapp.cinema.ratelimit.FixedWindowRateLimiter;

import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class ChatbotRateLimiter {

    private static final int MAX_REQUESTS = 10;

    private static final long WINDOW_MILLIS = 60_000L;

    private final Clock clock;

    private final FixedWindowRateLimiter<Long> limiter =
            new FixedWindowRateLimiter<>(

                    MAX_REQUESTS,

                    WINDOW_MILLIS

            );


    public ChatbotRateLimiter(Clock clock) {

        this.clock = clock;
    }


    public boolean tryAcquire(Long cinemaId) {

        return tryAcquireAt(

                cinemaId,

                clock.millis()

        );
    }


    boolean tryAcquireAt(

            Long cinemaId,

            long nowMillis

    ) {

        return limiter.tryAcquire(

                cinemaId,

                nowMillis

        );
    }
}