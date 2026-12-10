package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonObject;

class AppJwtTest {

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
    void tokenEndpointIssuesTheApplicationsOwnToken() {
        JsonObject body = spa.signIn(TestIdp.MARIA.subject());

        assertFalse(body.containsKey("id_token"));
        assertEquals("Bearer", body.getString("token_type"));
        assertEquals(3600, body.getLong("expires_in"));
        assertTrue(body.getString("access_token").length() > 0);
    }

    @Test
    void issuedTokenCarriesTheResolvedUser() {
        String token = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");

        HttpResponse<String> response = spa.getWithBearer("/protected", token);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("provider=mock;subject=" + TestIdp.MARIA.subject()), response.body());
        assertTrue(response.body().contains("roles=[member]"), response.body());
        assertTrue(response.body().contains("trail=high"), response.body());
    }

    @Test
    void meAnswersFromTheApplicationToken() {
        String token = spa.signIn(TestIdp.JOAO.subject()).getString("access_token");

        HttpResponse<String> response = spa.getWithBearer("/auth/me", token);

        assertEquals(200, response.statusCode());
        assertEquals(TestIdp.JOAO.subject(), new JsonObject(response.body()).getString("subject"));
    }

    @Test
    void alteredTokenIsRejected() {
        String token = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        String[] parts = token.split("\\.");
        String payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1])).replace(
                TestIdp.MARIA.subject(), TestIdp.JOAO.subject());
        String forged = parts[0] + "." + java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes()) + "." + parts[2];

        assertEquals(401, spa.getWithBearer("/protected", forged).statusCode());
    }
}
