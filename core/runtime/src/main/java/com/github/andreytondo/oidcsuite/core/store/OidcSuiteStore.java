package com.github.andreytondo.oidcsuite.core.store;

import java.time.Duration;
import java.util.Optional;

import io.smallrye.mutiny.Uni;

/**
 * Where the suite keeps the state that may be shared between instances: the users built for a token, the
 * request counters of the rate limit and the revoked tokens.
 * <p>
 * The default implementation lives in the memory of one instance. To share the state, for example through
 * Redis, declare a bean that implements this interface; it replaces the default one. Every operation maps to
 * a single command of a key-value store ({@code GET}, {@code SET key value PX ttl}, {@code DEL} and
 * {@code INCR} followed by {@code PEXPIRE} on the first call), and the suite already prefixes its keys with
 * {@code oidc-suite:}.
 * <p>
 * A failed operation never breaks a login on its own: a failed read of the user cache is a miss, a failed
 * count lets the request through, and only the check of revoked tokens refuses when it cannot be answered.
 */
public interface OidcSuiteStore {

    /** The value stored under {@code key}, if it is there and has not expired. */
    Uni<Optional<String>> get(String key);

    /** Stores {@code value} under {@code key} for {@code ttl}, replacing what was there. */
    Uni<Void> put(String key, String value, Duration ttl);

    /** Forgets {@code key}; does nothing when it is absent. */
    Uni<Void> remove(String key);

    /**
     * Adds one to the counter under {@code key}, creating it at one when it is absent or expired. A counter
     * created by this call expires after {@code ttl}; later calls do not extend it. {@link #get} returns the
     * value of a counter as decimal text (as Redis does for {@code INCR}); the rate limit reads the previous
     * window that way, and a store that cannot only makes the limit behave as fixed windows.
     */
    Uni<Counter> increment(String key, Duration ttl);

    /**
     * The state of a counter after an {@link #increment}.
     *
     * @param count how many times it was incremented since it was created
     * @param remaining how long until it expires
     */
    record Counter(long count, Duration remaining) {
    }
}
