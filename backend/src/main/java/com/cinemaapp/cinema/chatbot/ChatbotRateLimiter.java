package com.cinemaapp.cinema.chatbot;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Simple in-memory rate limiter for Cinema Manager AI requests.
 *
 * Limit per cinema account: up to 10 requests every 60 seconds.
 */
@Service
public class ChatbotRateLimiter {

    // Maximum requests allowed per window.
    private static final int MAX_REQUESTS = 10;

    // Window duration: 60 seconds.
    private static final long WINDOW_MILLIS = 60_000L;

    // Application clock injected by Spring.
    private final Clock clock;

    // Stores the request count for each cinema account.
    private final ConcurrentHashMap<Long, Window> windows =
            new ConcurrentHashMap<>();

    public ChatbotRateLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * Checks if the request is allowed at the current time.
     */
    public boolean tryAcquire(Long cinemaId) {

        if (cinemaId == null) {
            return false;
        }

        return tryAcquireAt(
                cinemaId,
                clock.millis()
        );
    }

    /**
     * Time-controlled method that is also easy to test.
     *
     * Package-private: not part of the public API outside the chatbot package.
     */
    boolean tryAcquireAt(
            Long cinemaId,
            long nowMillis
    ) {

        if (cinemaId == null) {
            return false;
        }

        AtomicBoolean allowed =
                new AtomicBoolean(false);

        // Use compute() so updates for the same cinemaId happen safely at the same time.
        windows.compute(cinemaId, (id, current) -> {

            // First request or the previous time window has ended.
            if (current == null ||
                    nowMillis < current.startedAtMillis() ||
                    nowMillis - current.startedAtMillis()
                            >= WINDOW_MILLIS) {

                allowed.set(true);

                return new Window(
                        nowMillis,
                        1
                );
            }

            // Reject when the limit is reached.
            if (current.count() >= MAX_REQUESTS) {

                return current;
            }

            // If still under the limit, increase the counter.
            allowed.set(true);

            return new Window(
                    current.startedAtMillis(),
                    current.count() + 1
            );
        });

        return allowed.get();
    }

    /**
     * Read-only window record.
     *
     * startedAtMillis - Time when the window started.
     * count - Number of accepted requests in this window.
     */
    private record Window(
            long startedAtMillis,
            int count
    ) {}
}