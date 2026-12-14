package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.quarkus.arc.DefaultBean;
import io.smallrye.mutiny.Uni;

/**
 * The store used when the application does not declare its own: entries live in the memory of this instance.
 * Expired entries are dropped when the table is full, and if that is not enough, the entry used least
 * recently goes.
 */
@DefaultBean
@ApplicationScoped
public class InMemoryStore implements OidcSuiteStore {

    private static final Duration PURGE_INTERVAL = Duration.ofSeconds(1);

    private record Entry(String value, long count, Instant expiresAt) {
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);
    private final int maxEntries;
    private final Clock clock;
    private Instant lastPurge = Instant.MIN;

    @Inject
    InMemoryStore(OidcSuiteConfig config) {
        this(config.store().maxEntries(), Clock.systemUTC());
    }

    InMemoryStore(int maxEntries, Clock clock) {
        this.maxEntries = maxEntries;
        this.clock = clock;
    }

    @Override
    public Uni<Optional<String>> get(String key) {
        synchronized (entries) {
            return Uni.createFrom()
                    .item(Optional.ofNullable(live(key)).map(e -> e.value() != null ? e.value() : String.valueOf(e.count())));
        }
    }

    @Override
    public Uni<Void> put(String key, String value, Duration ttl) {
        synchronized (entries) {
            Instant now = clock.instant();
            entries.put(key, new Entry(value, 0, now.plus(ttl)));
            makeRoom(now);
        }
        return Uni.createFrom().voidItem();
    }

    @Override
    public Uni<Void> remove(String key) {
        synchronized (entries) {
            entries.remove(key);
        }
        return Uni.createFrom().voidItem();
    }

    @Override
    public Uni<Counter> increment(String key, Duration ttl) {
        synchronized (entries) {
            Instant now = clock.instant();
            Entry current = live(key);
            Entry next = current == null ? new Entry(null, 1, now.plus(ttl))
                    : new Entry(null, current.count() + 1, current.expiresAt());
            entries.put(key, next);
            makeRoom(now);
            return Uni.createFrom().item(new Counter(next.count(), Duration.between(now, next.expiresAt())));
        }
    }

    int size() {
        synchronized (entries) {
            return entries.size();
        }
    }

    private Entry live(String key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return null;
        }
        if (!entry.expiresAt().isAfter(clock.instant())) {
            entries.remove(key);
            return null;
        }
        return entry;
    }

    private void makeRoom(Instant now) {
        if (entries.size() <= maxEntries) {
            return;
        }
        if (lastPurge.plus(PURGE_INTERVAL).isBefore(now)) {
            lastPurge = now;
            entries.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
        }
        Iterator<String> eldest = entries.keySet().iterator();
        while (entries.size() > maxEntries && eldest.hasNext()) {
            eldest.next();
            eldest.remove();
        }
    }
}
