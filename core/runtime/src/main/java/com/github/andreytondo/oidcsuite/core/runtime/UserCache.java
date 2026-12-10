package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;

/**
 * Remembers the users built for a token, so that provider calls and resolvers run once per token rather than
 * once per request. Entries expire after the configured time, and a full cache drops the entry used least
 * recently.
 */
@ApplicationScoped
public class UserCache {

    record Key(String provider, String subject, String tokenId) {
    }

    private record Entry(OidcSuiteUser user, Instant expiresAt) {
    }

    private final Map<Key, Entry> entries;
    private final Duration ttl;
    private final Clock clock;

    @Inject
    UserCache(OidcSuiteConfig config) {
        this(config.userCacheTtl(), config.userCacheMaxEntries(), Clock.systemUTC());
    }

    UserCache(Duration ttl, int maxEntries, Clock clock) {
        this.ttl = ttl;
        this.clock = clock;
        this.entries = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Key, Entry> eldest) {
                return size() > maxEntries;
            }
        });
    }

    Optional<OidcSuiteUser> get(Key key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expiresAt().isAfter(clock.instant())) {
            return Optional.of(entry.user());
        }
        entries.remove(key);
        return Optional.empty();
    }

    void put(Key key, OidcSuiteUser user) {
        if (ttl.isZero()) {
            return;
        }
        entries.put(key, new Entry(user, clock.instant().plus(ttl)));
    }
}
