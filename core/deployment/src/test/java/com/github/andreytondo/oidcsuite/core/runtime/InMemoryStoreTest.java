package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore.Counter;

class InMemoryStoreTest {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final MutableClock clock = new MutableClock();
    private final InMemoryStore store = new InMemoryStore(2, clock);

    @Test
    void returnsWhatWasStoredUntilItExpires() {
        store.put("a", "1", MINUTE).await().indefinitely();
        assertEquals(Optional.of("1"), get("a"));

        clock.advance(MINUTE);

        assertEquals(Optional.empty(), get("a"));
    }

    @Test
    void forgetsAKeyOnRequest() {
        store.put("a", "1", MINUTE).await().indefinitely();
        store.remove("a").await().indefinitely();

        assertEquals(Optional.empty(), get("a"));
    }

    @Test
    void dropsTheLeastRecentlyUsedEntryWhenFull() {
        store.put("a", "a", MINUTE).await().indefinitely();
        store.put("b", "b", MINUTE).await().indefinitely();
        get("a");
        store.put("c", "c", MINUTE).await().indefinitely();

        assertEquals(Optional.empty(), get("b"));
        assertEquals(Optional.of("a"), get("a"));
        assertEquals(Optional.of("c"), get("c"));
    }

    @Test
    void dropsExpiredEntriesBeforeUsedOnes() {
        store.put("short", "s", Duration.ofSeconds(5)).await().indefinitely();
        store.put("long", "l", MINUTE).await().indefinitely();
        get("short");
        clock.advance(Duration.ofSeconds(10));
        store.put("new", "n", MINUTE).await().indefinitely();

        assertEquals(2, store.size());
        assertEquals(Optional.of("l"), get("long"));
        assertEquals(Optional.of("n"), get("new"));
    }

    @Test
    void countsAndKeepsTheExpiryOfTheFirstCall() {
        assertEquals(1, increment("c", MINUTE).count());
        clock.advance(Duration.ofSeconds(20));
        Counter second = increment("c", MINUTE);

        assertEquals(2, second.count());
        assertEquals(Duration.ofSeconds(40), second.remaining());
    }

    @Test
    void startsOverWhenTheCounterExpires() {
        increment("c", MINUTE);
        increment("c", MINUTE);
        clock.advance(MINUTE);

        assertEquals(1, increment("c", MINUTE).count());
    }

    @Test
    void countersOfDifferentKeysAreIndependent() {
        increment("a", MINUTE);
        increment("a", MINUTE);

        assertTrue(increment("b", MINUTE).count() == 1);
    }

    private Optional<String> get(String key) {
        return store.get(key).await().indefinitely();
    }

    private Counter increment(String key, Duration ttl) {
        return store.increment(key, ttl).await().indefinitely();
    }
}
