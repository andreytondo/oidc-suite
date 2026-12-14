package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.net.http.HttpResponse;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

class AppJwtJwksTest {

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
    void publishesTheKeyThatSignsTheTokens() {
        String token = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        JsonObject header = new JsonObject(new String(Base64.getUrlDecoder().decode(token.split("\\.")[0])));

        HttpResponse<String> response = spa.get("/auth/.well-known/jwks.json");

        assertEquals(200, response.statusCode());
        JsonArray keys = new JsonObject(response.body()).getJsonArray("keys");
        assertEquals(1, keys.size());
        JsonObject key = keys.getJsonObject(0);
        assertEquals("RSA", key.getString("kty"));
        assertEquals("sig", key.getString("use"));
        assertEquals("RS256", key.getString("alg"));
        assertEquals(header.getString("kid"), key.getString("kid"));
    }

    @Test
    void thePublishedKeyVerifiesTheSignatureOfAnIssuedToken() throws Exception {
        String token = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        JsonObject key = new JsonObject(spa.get("/auth/.well-known/jwks.json").body()).getJsonArray("keys")
                .getJsonObject(0);
        String[] parts = token.split("\\.");

        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(
                new BigInteger(1, Base64.getUrlDecoder().decode(key.getString("n"))),
                new BigInteger(1, Base64.getUrlDecoder().decode(key.getString("e"))))));
        verifier.update((parts[0] + "." + parts[1]).getBytes());

        assertTrue(verifier.verify(Base64.getUrlDecoder().decode(parts[2])));
        assertFalse(key.containsKey("d"), "the private exponent must never be published");
    }
}
