package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class TokenRateLimitTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(TestIdp.class, Browser.class, Spa.class))
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret())
            .overrideConfigKey("quarkus.oidc-suite.endpoints.token.rate-limit.requests", "2");

    @Test
    void aClientThatExceedsTheLimitIsTurnedAway() {
        Spa spa = new Spa();

        assertEquals(400, spa.postToken("{}").statusCode());
        assertEquals(400, spa.postToken("{}").statusCode());
        HttpResponse<String> refused = spa.postToken("{}");

        assertEquals(429, refused.statusCode());
        assertTrue(Integer.parseInt(refused.headers().firstValue("Retry-After").orElseThrow()) > 0);
    }
}
