package com.github.andreytondo.oidcsuite.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;
import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore.Counter;

import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.test.QuarkusExtensionTest;

class RedisStoreTest {

    @RegisterExtension
    @Order(1)
    static final RedisServer REDIS = new RedisServer();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(RedisServer.class))
            .overrideConfigKey("quarkus.redis.hosts", "${" + RedisServer.HOSTS_PROPERTY + "}")
            .overrideConfigKey("quarkus.redis.devservices.enabled", "false");

    @Inject
    OidcSuiteStore store;

    @Inject
    RedisDataSource redis;

    @Test
    void redisReplacesTheInMemoryStore() {
        assertTrue(store.getClass().getName().contains("RedisStore"), store.getClass().getName());
    }

    @Test
    void returnsWhatWasStoredUntilItExpires() throws InterruptedException {
        store.put("t:expiring", "v", Duration.ofMillis(300)).await().indefinitely();
        assertEquals(Optional.of("v"), store.get("t:expiring").await().indefinitely());

        Thread.sleep(500);

        assertEquals(Optional.empty(), store.get("t:expiring").await().indefinitely());
    }

    @Test
    void forgetsAKeyOnRequest() {
        store.put("t:removed", "v", Duration.ofMinutes(1)).await().indefinitely();
        store.remove("t:removed").await().indefinitely();

        assertEquals(Optional.empty(), store.get("t:removed").await().indefinitely());
    }

    @Test
    void countsAndKeepsTheExpiryOfTheFirstCall() {
        Counter first = store.increment("t:counter", Duration.ofMinutes(1)).await().indefinitely();
        Counter second = store.increment("t:counter", Duration.ofMinutes(1)).await().indefinitely();

        assertEquals(1, first.count());
        assertEquals(2, second.count());
        assertTrue(second.remaining().toSeconds() > 55 && second.remaining().toSeconds() <= 60, second.remaining().toString());
    }

    @Test
    void aCounterThatLostItsExpiryGetsOneAgain() {
        // What an instance leaves behind when it dies between INCR and PEXPIRE: a counter that never ends.
        redis.value(String.class).set("t:immortal", "5");
        assertEquals(-1, redis.key().ttl("t:immortal"));

        Counter counter = store.increment("t:immortal", Duration.ofSeconds(30)).await().indefinitely();

        assertEquals(6, counter.count());
        assertTrue(counter.remaining().toSeconds() > 0 && counter.remaining().toSeconds() <= 30);
        assertTrue(redis.key().ttl("t:immortal") > 0);
    }
}
