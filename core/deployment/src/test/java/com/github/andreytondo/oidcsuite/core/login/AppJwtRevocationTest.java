package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class AppJwtRevocationTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class,
                    HighPriorityResolver.class))
            .overrideConfigKey("quarkus.oidc-suite.credential.mode", "app-jwt")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void logoutRevokesTheTokenItWasCalledWith() {
        String token = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        assertEquals(200, spa.getWithBearer("/protected", token).statusCode());

        assertEquals(204, spa.postWithBearer("/auth/logout", token).statusCode());

        assertEquals(401, spa.getWithBearer("/protected", token).statusCode());
    }

    @Test
    void logoutLeavesTheOtherTokensOfTheUserAlone() {
        String first = spa.signIn(TestIdp.JOAO.subject()).getString("access_token");
        String second = spa.signIn(TestIdp.JOAO.subject()).getString("access_token");

        spa.postWithBearer("/auth/logout", first);

        assertEquals(401, spa.getWithBearer("/protected", first).statusCode());
        assertEquals(200, spa.getWithBearer("/protected", second).statusCode());
    }

    @Test
    void logoutFromEverywhereRevokesEveryTokenOfTheUser() {
        String first = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        String second = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        String other = spa.signIn(TestIdp.JOAO.subject()).getString("access_token");

        assertEquals(204, spa.postWithBearer("/auth/logout?all=true", first).statusCode());

        assertEquals(401, spa.getWithBearer("/protected", first).statusCode());
        assertEquals(401, spa.getWithBearer("/protected", second).statusCode());
        assertEquals(200, spa.getWithBearer("/protected", other).statusCode());
    }

    @Test
    void logoutNeedsAnApplicationToken() {
        assertEquals(401, spa.postWithBearer("/auth/logout", "not-a-token").statusCode());
    }
}
