package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonObject;

/** A single-page application keeps the user signed in by trading the refresh token the provider issued. */
class RefreshFlowTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp(MockProfile.GOOGLE);

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class))
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", IDP.config().clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", IDP.config().clientSecret());

    private final Spa spa = new Spa(IDP.config());

    @Test
    void signInHandsOverTheRefreshTokenAndRefreshGivesNewTokens() {
        JsonObject signedIn = spa.signIn(IDP.config().users().get(0).subject());
        String refreshToken = signedIn.getString("refresh_token");
        assertNotNull(refreshToken);

        var response = spa.refresh(refreshToken);

        assertEquals(200, response.statusCode());
        JsonObject refreshed = new JsonObject(response.body());
        assertEquals(refreshToken, refreshed.getString("refresh_token"));
        assertEquals(200, spa.getWithBearer("/protected", refreshed.getString("id_token")).statusCode());
    }

    @Test
    void unknownRefreshTokenIsRejected() {
        assertEquals(401, spa.refresh("not-a-refresh-token").statusCode());
    }

    @Test
    void refreshWithoutATokenIsABadRequest() {
        assertEquals(400, spa.postRaw("/auth/mock/refresh", "{}").statusCode());
    }
}
