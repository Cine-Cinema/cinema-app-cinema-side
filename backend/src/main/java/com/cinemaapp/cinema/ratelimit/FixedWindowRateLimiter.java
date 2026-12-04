package com.cinemaapp.cinema.ratelimit;

import java.util.HashMap;
import java.util.Map;

/**
 * Thread-safe in-memory fixed-window rate limiter shared by authentication and chatbot endpoints.
 *
 * <p>Tracks request counts per key (such as IP address, normalized email, or {@code cinemaId})
 * within a fixed millisecond window, evicts expired windows on access, and caps tracked keys
 * at {@value #MAX_TRACKED_KEYS} to prevent memory exhaustion attacks.
 */
public class FixedWindowRateLimiter<K> {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxRequests;

    private final long windowMillis;

    private final Map<K, Window> windows =
            new HashMap<>();


    public FixedWindowRateLimiter(

            int maxRequests,

            long windowMillis

    ) {

        if (maxRequests <= 0 || windowMillis <= 0) {

            throw new IllegalArgumentException(
                    "Invalid rate limit configuration"
            );
        }

        this.maxRequests = maxRequests;

        this.windowMillis = windowMillis;
    }

    /**
     * Attempts to consume one request slot for {@code key} at {@code nowMillis}.
     *
     * @param key       rate-limit bucket identifier (must not be null)
     * @param nowMillis current epoch timestamp in milliseconds
     * @return {@code true} if the request is allowed, or {@code false} if limit/capacity is reached
     */
    public synchronized boolean tryAcquire(

            K key,

            long nowMillis

    ) {

        // 1. Reject invalid identifiers.

        if (key == null) {

            return false;
        }


        // 2. Remove expired windows so memory stays bounded over time.

        windows.entrySet().removeIf(

                entry ->
                        nowMillis >=
                                entry.getValue().expiresAtMillis()
        );


        // 3. Find the existing request window for this key.

        Window current = windows.get(key);


        // 4. Create a new window if none is active, guarding against key-flooding DoS.

        if (current == null) {

            if (windows.size() >= MAX_TRACKED_KEYS) {

                return false;
            }

            windows.put(

                    key,

                    new Window(

                            1,

                            nowMillis + windowMillis

                    )
            );

            return true;
        }


        // 5. Reject requests once the window's limit is reached.

        if (current.count() >= maxRequests) {

            return false;
        }


        // 6. Increment the request counter while preserving the window expiration timestamp.

        windows.put(

                key,

                new Window(

                        current.count() + 1,

                        current.expiresAtMillis()

                )
        );

        return true;
    }


    private record Window(

            int count,

            long expiresAtMillis

    ) {

    }
}
