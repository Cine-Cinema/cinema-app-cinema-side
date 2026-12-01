package com.cinemaapp.cinema.chatbot;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cinema Manager AI requests සඳහා
 * simple in-memory rate limiter.
 *
 * එක් cinema account එකකට:
 * උපරිම requests 10ක් / තත්පර 60ක්.
 */
@Service
public class ChatbotRateLimiter {

    // Maximum requests allowed per window.
    private static final int MAX_REQUESTS = 10;

    // Window duration: 60 seconds.
    private static final long WINDOW_MILLIS = 60_000L;

    // Application Clock එක Spring inject කරනවා.
    private final Clock clock;

    // එක් cinema account එකක request count එක store කරනවා.
    private final ConcurrentHashMap<Long, Window> windows =
            new ConcurrentHashMap<>();

    public ChatbotRateLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * Current time අනුව request එකට
     * අවසර තිබෙනවාද පරීක්ෂා කරයි.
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
     * Test කිරීමටත් භාවිත කළ හැකි
     * time-controlled implementation එක.
     *
     * Package-private:
     * මෙම method එක chatbot package එකෙන්
     * පිටත public API එකක් නොවේ.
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

        // compute() මඟින් එකම cinemaId එක සඳහා
        // concurrent updates atomically සිදු කරනවා.
        windows.compute(cinemaId, (id, current) -> {

            // පළමු request එක හෝ
            // previous window එක අවසන් වූ විට.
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

            // Limit එකට පැමිණි විට reject කරනවා.
            if (current.count() >= MAX_REQUESTS) {

                return current;
            }

            // තවම limit එකට පැමිණ නැත්නම්
            // counter එක වැඩි කරනවා.
            allowed.set(true);

            return new Window(
                    current.startedAtMillis(),
                    current.count() + 1
            );
        });

        return allowed.get();
    }

    /**
     * Immutable record එකක්.
     *
     * startedAtMillis - Window එක පටන්ගත් වෙලාව.
     * count - එම window එකේ accepted request ගණන.
     */
    private record Window(
            long startedAtMillis,
            int count
    ) {}
}