package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Duration;

import org.jboss.logging.Logger;

import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.smallrye.mutiny.Uni;

/**
 * Counts the requests of each client in fixed windows, in the {@link OidcSuiteStore}. Deliberately small: it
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

    RateLimiter(OidcSuiteStore store, int limit, Duration window) {
        this(store, limit, window, "");
    }

    /** {@code scope} keeps the counters of one group of endpoints apart from those of another. */
    RateLimiter(OidcSuiteStore store, int limit, Duration window, String scope) {
        this.prefix = scope.isEmpty() ? "oidc-suite:rate:" : "oidc-suite:rate:" + scope + ":";
        this.store = store;
        this.limit = limit;
        this.window = window;
    }

    Uni<Verdict> check(String client) {
        return store.increment(prefix + client, window)
                .map(counter -> counter.count() <= limit ? ALLOWED : new Verdict(false, counter.remaining()))
                .onFailure().recoverWithItem(failure -> {
                    LOG.warnf(failure, "Cannot count the request of %s; letting it through", client);
                    return ALLOWED;
                });
    }
}
