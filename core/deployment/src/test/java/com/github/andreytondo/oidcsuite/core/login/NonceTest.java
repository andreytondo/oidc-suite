package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonObject;

/** An ID token handed to the token endpoint is tied to the login that began on the client by its nonce. */
class NonceTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class))
            .overrideConfigKey("quarkus.oidc-suite.endpoints.token.require-nonce", "true")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    /** The ID token of a login that was started with the nonce {@code "nonce"}. */
    private String idToken() {
        return spa.signIn(TestIdp.MARIA.subject()).getString("id_token");
    }

    @Test
    void idTokenWithTheNonceOfTheLoginIsAccepted() {
        String body = new JsonObject().put("id_token", idToken()).put("nonce", "nonce").encode();

        assertEquals(200, spa.postToken(body).statusCode());
    }

    @Test
    void idTokenWithAnotherNonceIsRejected() {
        String body = new JsonObject().put("id_token", idToken()).put("nonce", "other").encode();

        assertEquals(401, spa.postToken(body).statusCode());
    }

    @Test
    void idTokenWithoutANonceIsRejectedWhenTheEndpointRequiresOne() {
        assertEquals(401, spa.postToken(new JsonObject().put("id_token", idToken()).encode()).statusCode());
    }

    @Test
    void codeExchangeNeedsNoNonce() {
        assertEquals(200, spa.exchange(spa.authorizationCode(TestIdp.MARIA.subject()), Spa.VERIFIER).statusCode());
    }
}
