package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class UserCacheTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class,
                    CountingResolver.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "mock")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    @Inject
    CountingResolver resolver;

    @Test
    void resolversRunOncePerTokenInsteadOfOncePerRequest() {
        Browser browser = new Browser();
        browser.signIn("/protected", TestIdp.MARIA.subject());
        browser.get(Browser.APP + "/protected");
        browser.get(Browser.APP + "/protected");

        assertEquals(1, resolver.calls());
    }
}
