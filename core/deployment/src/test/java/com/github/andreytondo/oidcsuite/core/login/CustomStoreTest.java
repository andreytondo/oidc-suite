package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.quarkus.test.QuarkusExtensionTest;
import io.smallrye.mutiny.Uni;

/** A store declared by the application replaces the in-memory one for the user cache and the rate limit. */
class CustomStoreTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class,
                    RecordingStore.class))
            .overrideConfigKey("quarkus.oidc-suite.store.require-shared", "true")
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "mock")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    @Inject
    RecordingStore store;

    @Test
    void theUserCacheLivesInTheApplicationsStore() {
        Browser browser = new Browser();
        browser.signIn("/protected", TestIdp.MARIA.subject());
        browser.get(Browser.APP + "/protected");

        assertTrue(store.values.keySet().stream().anyMatch(key -> key.startsWith("oidc-suite:user:mock:")),
                store.values.keySet().toString());
    }

    @Test
    void theRateLimitCountsInTheApplicationsStore() {
        long before = store.increments.get();

        new Spa().postToken("{}");

        assertEquals(before + 1, store.increments.get());
    }

    /** A singleton, so that the test reads the instance itself and not a client proxy. */
    @Singleton
    public static class RecordingStore implements OidcSuiteStore {

        final Map<String, String> values = new ConcurrentHashMap<>();
        final AtomicLong increments = new AtomicLong();

        @Override
        public Uni<Optional<String>> get(String key) {
            return Uni.createFrom().item(Optional.ofNullable(values.get(key)));
        }

        @Override
        public Uni<Void> put(String key, String value, Duration ttl) {
            values.put(key, value);
            return Uni.createFrom().voidItem();
        }

        @Override
        public Uni<Void> remove(String key) {
            values.remove(key);
            return Uni.createFrom().voidItem();
        }

        @Override
        public Uni<Counter> increment(String key, Duration ttl) {
            increments.incrementAndGet();
            return Uni.createFrom().item(new Counter(1, ttl));
        }
    }
}
