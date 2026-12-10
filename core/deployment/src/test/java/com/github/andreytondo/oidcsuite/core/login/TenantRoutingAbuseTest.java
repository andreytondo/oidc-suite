package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonObject;

/**
 * The issuer of a bearer token only picks the provider that will verify it; it must never be what grants
 * access.
 */
class TenantRoutingAbuseTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class,
                    ForgedToken.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "mock")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void tokenNamingTheProvidersIssuerButSignedByAnotherKeyIsRejected() {
        String forged = ForgedToken.claiming(TestIdp.issuer(), TestIdp.MARIA.subject(), TestIdp.CONFIG.clientId());

        assertEquals(401, spa.getWithBearer("/protected", forged).statusCode());
    }

    @Test
    void tokenFromAnUnknownIssuerIsRejectedEvenWithADefaultProvider() {
        String forged = ForgedToken.claiming("https://evil.example.com", TestIdp.MARIA.subject(),
                TestIdp.CONFIG.clientId());

        assertEquals(401, spa.getWithBearer("/protected", forged).statusCode());
    }

    @Test
    void tokenClaimingTheApplicationsIssuerIsRejectedWhenTheApplicationIssuesNoTokens() {
        String forged = ForgedToken.claiming("oidc-suite", TestIdp.MARIA.subject(), TestIdp.CONFIG.clientId());

        assertEquals(401, spa.getWithBearer("/protected", forged).statusCode());
    }

    @Test
    void malformedBearerCredentialsAreRejectedWithoutAServerError() {
        for (String credential : List.of("not-a-token", "a.b", "a.b.c", "e30.e30.e30", "x.!!!.y", "....")) {
            assertEquals(401, spa.getWithBearer("/protected", credential).statusCode(), credential);
        }
    }

    @Test
    void forgedTokenCannotBeExchangedAtTheTokenEndpoint() {
        String forged = ForgedToken.claiming(TestIdp.issuer(), TestIdp.MARIA.subject(), TestIdp.CONFIG.clientId());

        assertEquals(401, spa.postToken(new JsonObject().put("id_token", forged).encode()).statusCode());
    }
}
