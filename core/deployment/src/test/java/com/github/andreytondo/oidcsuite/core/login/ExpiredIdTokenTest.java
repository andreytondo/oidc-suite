package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

/** Without an application token of its own, a SPA is only as signed in as the ID token it holds. */
class ExpiredIdTokenTest {

    private static final Duration PROVIDER_TOKEN_LIFETIME = Duration.ofSeconds(3);

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp(MockProfile.GOVBR, PROVIDER_TOKEN_LIFETIME);

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class))
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void idTokenIsRefusedOnceItExpired() throws InterruptedException {
        String idToken = spa.signIn(TestIdp.MARIA.subject()).getString("id_token");
        assertEquals(200, spa.getWithBearer("/protected", idToken).statusCode());

        Thread.sleep(PROVIDER_TOKEN_LIFETIME.plusSeconds(1).toMillis());

        assertEquals(401, spa.getWithBearer("/protected", idToken).statusCode());
    }
}
