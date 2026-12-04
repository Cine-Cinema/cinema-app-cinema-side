package com.cinemaapp.cinema.ratelimit;

import java.util.HashMap;
import java.util.Map;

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


    public synchronized boolean tryAcquire(

            K key,

            long nowMillis

    ) {

        // 1. Reject invalid identifiers.

        if (key == null) {

            return false;
        }


        // 2. Remove expired windows.

        windows.entrySet().removeIf(

                entry ->
                        nowMillis >=
                                entry.getValue().expiresAtMillis()
        );


        // 3. Find the existing request window.

        Window current = windows.get(key);


        // 4. Create a new window if necessary.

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


        // 5. Reject requests exceeding the limit.

        if (current.count() >= maxRequests) {

            return false;
        }


        // 6. Increment the request counter.

        windows.put(

                key,

                new Window(

                        current.count() + 1,

                        current.expiresAtMillis()

                )
        );

        return true;
    }


    // 7. Store the state of one request window.

    private record Window(

            int count,

            long expiresAtMillis

    ) {

    }
}