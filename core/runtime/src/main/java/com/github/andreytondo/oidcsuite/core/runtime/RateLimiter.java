package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Clock;
import java.time.Duration;

import org.jboss.logging.Logger;

import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.smallrye.mutiny.Uni;

/**
 * Counts the requests of each client in a sliding window, in the {@link OidcSuiteStore}. The time is cut in
 * windows of the configured length; a request counts as the requests of the current window plus the share of
 * the previous window that the sliding window still covers. A client therefore cannot spend the limit at the
 * end of one window and again at the start of the next, as it could with fixed windows. Deliberately small: it
 * protects the application against a client that hammers an endpoint, and leaves real traffic shaping to a
 * gateway. When the store fails, the request is let through, so that an outage of the store does not take
 * the sign-in down with it.
 */
final class RateLimiter {

    private static final Logger LOG = Logger.getLogger(RateLimiter.class);
    private static final Verdict ALLOWED = new Verdict(true, Duration.ZERO);

    /** The outcome of a request: whether it may proceed and, if not, how long until the window ends. */
    record Verdict(boolean allowed, Duration retryAfter) {
    }

    private final OidcSuiteStore store;
    private final int limit;
    private final Duration window;
    private final String prefix;
    private final Clock clock;

    RateLimiter(OidcSuiteStore store, int limit, Duration window) {
        this(store, limit, window, "", Clock.systemUTC());
    }

    RateLimiter(OidcSuiteStore store, int limit, Duration window, String scope) {
        this(store, limit, window, scope, Clock.systemUTC());
    }

    /** {@code scope} keeps the counters of one group of endpoints apart from those of another. */
    RateLimiter(OidcSuiteStore store, int limit, Duration window, String scope, Clock clock) {
        this.clock = clock;
        this.prefix = scope.isEmpty() ? "oidc-suite:rate:" : "oidc-suite:rate:" + scope + ":";
        this.store = store;
        this.limit = limit;
        this.window = window;
    }

    private static long parse(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    Uni<Verdict> check(String client) {
        long windowMillis = window.toMillis();
        long now = clock.millis();
        long index = now / windowMillis;
        long elapsed = now % windowMillis;
        String current = prefix + client + ":" + index;
        String previous = prefix + client + ":" + (index - 1);

        return store.increment(current, window.multipliedBy(2))
                .flatMap(counter -> store.get(previous).map(last -> {
                    long before = last.map(RateLimiter::parse).orElse(0L);
                    double weight = 1.0 - (double) elapsed / windowMillis;
                    double estimate = before * weight + counter.count();
                    return estimate <= limit ? ALLOWED
                            : new Verdict(false, Duration.ofMillis(windowMillis - elapsed));
                }))
                .onFailure().recoverWithItem(failure -> {
                    LOG.warnf(failure, "Cannot count the request of %s; letting it through", client);
                    return ALLOWED;
                });
    }
}
