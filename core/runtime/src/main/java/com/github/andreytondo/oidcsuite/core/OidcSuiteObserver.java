package com.github.andreytondo.oidcsuite.core;

import java.time.Duration;

/**
 * Hears what happens inside the suite that its events do not cover, such as every lookup of the user cache.
 * Declare a CDI bean that implements it to feed metrics or logs; every method does nothing by default. The
 * methods run on the request path, so they must be quick and must not throw.
 * <p>
 * Logins, logouts and token renewals are the CDI events of {@code com.github.andreytondo.oidcsuite.core.event}.
 */
public interface OidcSuiteObserver {

    /** The user of a token was looked up in the cache; {@code hit} tells whether it was there. */
    default void userCacheLookup(boolean hit) {
    }

    /** A request was turned away by the rate limit. */
    default void rateLimited() {
    }

    /**
     * The suite called the identity provider.
     *
     * @param provider the id of the provider
     * @param operation {@code discovery}, {@code keys}, {@code token} or {@code refresh}
     * @param duration how long the call took
     * @param success whether the provider answered as expected
     */
    default void providerCall(String provider, String operation, Duration duration, boolean success) {
    }

    /**
     * A single-page application asked the token or refresh endpoint to sign it in.
     *
     * @param provider the id of the provider
     * @param outcome {@code success}, {@code rejected} (bad credentials) or {@code unavailable} (the provider
     *        could not be reached)
     */
    default void tokenRequest(String provider, String outcome) {
    }
}
