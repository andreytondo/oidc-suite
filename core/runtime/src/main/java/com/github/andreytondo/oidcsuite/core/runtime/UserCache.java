package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;

/**
 * Remembers the users built for a token, so that provider calls and resolvers run once per token rather than
 * once per request. Entries expire after the configured time; a full cache is emptied rather than tracked.
 */
@ApplicationScoped
public class UserCache {

    static final int MAX_ENTRIES = 10_000;

    record Key(String provider, String subject, String tokenId) {
    }

    private record Entry(OidcSuiteUser user, Instant expiresAt) {
    }

    private final Map<Key, Entry> entries = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock clock;

    @Inject
    UserCache(OidcSuiteConfig config) {
        this(config.userCacheTtl(), Clock.systemUTC());
    }

    UserCache(Duration ttl, Clock clock) {
        this.ttl = ttl;
        this.clock = clock;
    }

    Optional<OidcSuiteUser> get(Key key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expiresAt().isAfter(clock.instant())) {
            return Optional.of(entry.user());
        }
        entries.remove(key, entry);
        return Optional.empty();
    }

    void put(Key key, OidcSuiteUser user) {
        if (ttl.isZero()) {
            return;
        }
        if (entries.size() >= MAX_ENTRIES) {
            entries.clear();
        }
        entries.put(key, new Entry(user, clock.instant().plus(ttl)));
    }
}
