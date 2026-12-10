package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private final MutableClock clock = new MutableClock();
    private final RateLimiter limiter = new RateLimiter(2, Duration.ofMinutes(1), clock);

    @Test
    void allowsTheConfiguredNumberOfRequestsPerWindow() {
        assertTrue(limiter.check("a").allowed());
        assertTrue(limiter.check("a").allowed());
        assertFalse(limiter.check("a").allowed());
    }

    @Test
    void tellsHowLongUntilTheWindowEnds() {
        limiter.check("a");
        limiter.check("a");
        clock.advance(Duration.ofSeconds(20));

        assertEquals(Duration.ofSeconds(40), limiter.check("a").retryAfter());
    }

    @Test
    void clientsDoNotShareTheirCount() {
        limiter.check("a");
        limiter.check("a");

        assertTrue(limiter.check("b").allowed());
    }

    @Test
    void startsOverWhenTheWindowEnds() {
        limiter.check("a");
        limiter.check("a");
        limiter.check("a");
        clock.advance(Duration.ofMinutes(1));

        assertTrue(limiter.check("a").allowed());
    }

    @Test
    void forgetsExpiredClientsWhenTheTableIsFull() {
        for (int i = 0; i < RateLimiter.MAX_TRACKED_CLIENTS; i++) {
            limiter.check("client-" + i);
        }
        clock.advance(Duration.ofMinutes(2));

        assertTrue(limiter.check("new").allowed());
    }

    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2030-01-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
