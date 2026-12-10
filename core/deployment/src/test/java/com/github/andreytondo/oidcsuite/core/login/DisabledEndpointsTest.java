package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class DisabledEndpointsTest {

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
            .overrideConfigKey("quarkus.oidc-suite.endpoints.providers.enabled", "false")
            .overrideConfigKey("quarkus.oidc-suite.endpoints.token.enabled", "false")
            .overrideConfigKey("quarkus.oidc-suite.endpoints.me.enabled", "false");

    @Test
    void disabledEndpointsAreNotServed() {
        Browser browser = new Browser();

        assertEquals(404, browser.get(Browser.APP + "/auth/providers").statusCode());
        assertEquals(404, browser.get(Browser.APP + "/auth/me").statusCode());
        assertEquals(404, new Spa().postToken("{}").statusCode());
    }
}
