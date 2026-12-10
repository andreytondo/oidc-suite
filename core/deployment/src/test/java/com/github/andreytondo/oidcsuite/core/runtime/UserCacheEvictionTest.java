package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.runtime.UserCache.Key;

class UserCacheEvictionTest {

    private final UserCache cache = new UserCache(Duration.ofMinutes(1), 2, Clock.systemUTC());

    @Test
    void dropsTheLeastRecentlyUsedEntryWhenFull() {
        cache.put(key("a"), user("a"));
        cache.put(key("b"), user("b"));
        cache.get(key("a"));
        cache.put(key("c"), user("c"));

        assertTrue(cache.get(key("b")).isEmpty());
        assertEquals("a", cache.get(key("a")).orElseThrow().subject());
        assertEquals("c", cache.get(key("c")).orElseThrow().subject());
    }

    @Test
    void keepsEverythingWhileThereIsRoom() {
        cache.put(key("a"), user("a"));
        cache.put(key("b"), user("b"));

        assertTrue(cache.get(key("a")).isPresent());
        assertTrue(cache.get(key("b")).isPresent());
    }

    private static Key key(String subject) {
        return new Key("mock", subject, "token-" + subject);
    }

    private static OidcSuiteUser user(String subject) {
        return new OidcSuiteUser("mock", subject, subject, null, false, null, Set.of(), Map.of());
    }
}
