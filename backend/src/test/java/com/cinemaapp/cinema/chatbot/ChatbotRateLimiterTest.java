package com.cinemaapp.cinema.chatbot;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ChatbotRateLimiterTest {

    private ChatbotRateLimiter newLimiter() {
        return new ChatbotRateLimiter(
                Clock.systemUTC()
        );
    }

    /**
     * First 10 requests allowed.
     * Request 11 rejected.
     */
    @Test
    void allowsTenRequestsAndBlocksEleventh() {

        ChatbotRateLimiter limiter = newLimiter();

        Long cinemaId = 1L;
        long now = 1000L;

        // First 10 requests.
        for (int i = 0; i < 10; i++) {

            assertTrue(
                    limiter.tryAcquireAt(cinemaId, now)
            );
        }

        // Eleventh request.
        assertFalse(
                limiter.tryAcquireAt(cinemaId, now)
        );
    }

    /**
     * A fresh 60-second window resets the counter.
     */
    @Test
    void allowsRequestsAfterWindowExpires() {

        ChatbotRateLimiter limiter = newLimiter();

        Long cinemaId = 1L;

        long start = 1000L;

        // Consume all 10 requests.
        for (int i = 0; i < 10; i++) {
            assertTrue(
                    limiter.tryAcquireAt(cinemaId, start)
            );
        }

        // Still inside the window.
        assertFalse(
                limiter.tryAcquireAt(
                        cinemaId,
                        start + 59_999L
                )
        );

        // New window begins.
        assertTrue(
                limiter.tryAcquireAt(
                        cinemaId,
                        start + 60_000L
                )
        );
    }

    /**
     * Each authenticated cinema account
     * has an independent rate-limit counter.
     */
    @Test
    void separatesDifferentCinemaAccounts() {

        ChatbotRateLimiter limiter = newLimiter();

        // Cinema account 1 uses all its requests.
        for (int i = 0; i < 10; i++) {
            limiter.tryAcquireAt(1L, 1000L);
        }

        assertFalse(
                limiter.tryAcquireAt(1L, 1000L)
        );

        // Another account has its own counter.
        assertTrue(
                limiter.tryAcquireAt(2L, 1000L)
        );
    }

    /**
     * Concurrent requests must not
     * bypass the limit.
     */
    @Test
    void concurrentRequestsCannotExceedLimit()
            throws Exception {

        ChatbotRateLimiter limiter = newLimiter();

        ExecutorService executor =
                Executors.newFixedThreadPool(8);

        try {

            List<Callable<Boolean>> tasks =
                    IntStream.range(0, 30)
                            .mapToObj(i ->
                                    (Callable<Boolean>) () ->
                                            limiter.tryAcquireAt(
                                                    1L,
                                                    1000L
                                            )
                            )
                            .toList();

            List<Future<Boolean>> results =
                    executor.invokeAll(tasks);

            int allowedCount = 0;

            for (Future<Boolean> result : results) {

                if (result.get()) {
                    allowedCount++;
                }
            }

            assertEquals(
                    10,
                    allowedCount
            );

        } finally {

            executor.shutdownNow();
        }
    }
}