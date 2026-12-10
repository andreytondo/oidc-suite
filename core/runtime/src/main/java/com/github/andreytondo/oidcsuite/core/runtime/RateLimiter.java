package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts the requests of each client in fixed windows. Deliberately small: it protects one instance
 * against a client that hammers an endpoint, and leaves real traffic shaping to a gateway.
 */
final class RateLimiter {

    /** The outcome of a request: whether it may proceed and, if not, how long until the window ends. */
    record Verdict(boolean allowed, Duration retryAfter) {
    }

    private record Window(Instant start, int count) {
    }

    static final int MAX_TRACKED_CLIENTS = 10_000;

    private final int limit;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    RateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.window = window;
        this.clock = clock;
    }

    Verdict check(String client) {
        Instant now = clock.instant();
        if (windows.size() >= MAX_TRACKED_CLIENTS) {
            windows.values().removeIf(w -> !w.start().plus(window).isAfter(now));
        }
        Window current = windows.compute(client, (key, existing) -> {
            if (existing == null || !existing.start().plus(window).isAfter(now)) {
                return new Window(now, 1);
            }
            return new Window(existing.start(), existing.count() + 1);
        });
        if (current.count() <= limit) {
            return new Verdict(true, Duration.ZERO);
        }
        return new Verdict(false, Duration.between(now, current.start().plus(window)));
    }
}
