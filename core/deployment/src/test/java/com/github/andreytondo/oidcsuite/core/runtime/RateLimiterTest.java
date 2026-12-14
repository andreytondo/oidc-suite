package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.smallrye.mutiny.Uni;

class RateLimiterTest {

    private final MutableClock clock = new MutableClock();
    private final RateLimiter limiter = new RateLimiter(new InMemoryStore(100, clock), 2, Duration.ofMinutes(1), "", clock);

    @Test
    void allowsTheConfiguredNumberOfRequestsPerWindow() {
        assertTrue(check(limiter, "a").allowed());
        assertTrue(check(limiter, "a").allowed());
        assertFalse(check(limiter, "a").allowed());
    }

    @Test
    void tellsHowLongUntilTheWindowEnds() {
        check(limiter, "a");
        check(limiter, "a");
        clock.advance(Duration.ofSeconds(20));

        assertEquals(Duration.ofSeconds(40), check(limiter, "a").retryAfter());
    }

    @Test
    void clientsDoNotShareTheirCount() {
        check(limiter, "a");
        check(limiter, "a");

        assertTrue(check(limiter, "b").allowed());
    }

    @Test
    void startsOverWhenTheWindowEnds() {
        check(limiter, "a");
        check(limiter, "a");
        check(limiter, "a");
        clock.advance(Duration.ofMinutes(2));

        assertTrue(check(limiter, "a").allowed());
    }

    @Test
    void aBurstAtTheEndOfAWindowStillCountsAtTheStartOfTheNext() {
        clock.advance(Duration.ofSeconds(50));
        assertTrue(check(limiter, "a").allowed());
        assertTrue(check(limiter, "a").allowed());
        clock.advance(Duration.ofSeconds(15));

        // 5 s into the next window, 55 s of the previous one are still covered: the two earlier requests count
        assertFalse(check(limiter, "a").allowed());
    }

    @Test
    void theEarlierWindowFadesAsTimePasses() {
        clock.advance(Duration.ofSeconds(50));
        check(limiter, "a");
        check(limiter, "a");
        clock.advance(Duration.ofSeconds(70));

        // 60 s into the next window nothing of the previous one is left
        assertTrue(check(limiter, "a").allowed());
    }

    @Test
    void letsRequestsThroughWhenTheStoreFails() {
        RateLimiter broken = new RateLimiter(new BrokenStore(), 1, Duration.ofMinutes(1));

        assertTrue(check(broken, "a").allowed());
        assertTrue(check(broken, "a").allowed());
    }

    private static RateLimiter.Verdict check(RateLimiter limiter, String client) {
        return limiter.check(client).await().indefinitely();
    }

    private static final class BrokenStore implements OidcSuiteStore {

        @Override
        public Uni<Optional<String>> get(String key) {
            return down();
        }

        @Override
        public Uni<Void> put(String key, String value, Duration ttl) {
            return down();
        }

        @Override
        public Uni<Void> remove(String key) {
            return down();
        }

        @Override
        public Uni<Counter> increment(String key, Duration ttl) {
            return down();
        }

        private static <T> Uni<T> down() {
            return Uni.createFrom().failure(new IllegalStateException("store is down"));
        }
    }
}
