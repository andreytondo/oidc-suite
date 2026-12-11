package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

/**
 * A token the provider issued for another application must not open this one's protected resources when sent
 * as a bearer credential either, or any app that shares the provider could replay its users' tokens here.
 */
class BearerAudienceTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class))
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", "some-other-application")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void bearerTokenIssuedForAnotherClientIsRejected() {
        String idToken = IDP.idToken(TestIdp.MARIA, TestIdp.issuer());

        assertEquals(401, spa.getWithBearer("/protected", idToken).statusCode());
    }
}
