package com.github.andreytondo.oidcsuite.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.core.login.ProtectedResource;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.quarkus.test.QuarkusExtensionTest;

class MetricsTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class, Registries.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "demo")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.scopes", "openid,email,profile")
            .overrideConfigKey("quarkus.oidc-suite.endpoints.token.rate-limit.requests", "1");

    /** The composite registry is a no-op until a real one is added to it. */
    @Singleton
    static class Registries {
        @Produces
        @Singleton
        SimpleMeterRegistry simple() {
            return new SimpleMeterRegistry();
        }
    }

    @Inject
    SimpleMeterRegistry registry;

    @Test
    void loginsAndCacheLookupsAreCounted() {
        String subject = MockIdpConfig.defaults(MockProfile.GOOGLE).users().get(0).subject();

        assertEquals(200, new Browser().signIn("/protected", subject).statusCode());

        assertTrue(registry.counter("oidc.suite.login", "provider", "demo", "outcome", "success").count() >= 1);
        assertTrue(registry.find("oidc.suite.user.cache").counters().stream().mapToDouble(c -> c.count()).sum() >= 1);
    }

    @Test
    void rateLimitedRequestsAreCounted() throws Exception {
        HttpClient http = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder(URI.create(Browser.APP + "/auth/demo/token"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build();
        http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(429, http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());

        assertTrue(registry.counter("oidc.suite.rate.limited").count() >= 1);
    }
}
