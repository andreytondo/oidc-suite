package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application that already configures {@code quarkus.oidc} keeps it: requests the suite has no claim on are
 * left to that tenant.
 */
class CoexistenceTest {

    static final String OWN_ISSUER = "https://sso.own-application.example";

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, OwnResource.class, TestIdp.class,
                    Browser.class, Spa.class, ForgedToken.class))
            .overrideConfigKey("quarkus.oidc.devservices.enabled", "false")
            .overrideConfigKey("quarkus.keycloak.devservices.enabled", "false")
            .overrideConfigKey("quarkus.oidc.application-type", "service")
            .overrideConfigKey("quarkus.oidc.public-key", ForgedToken.publicKey())
            .overrideConfigKey("quarkus.oidc.token.issuer", OWN_ISSUER)
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void tokenOfTheApplicationsOwnIssuerIsVerifiedByItsOwnTenant() {
        String token = ForgedToken.claiming(OWN_ISSUER, "own-user", "own-client");

        var response = spa.getWithBearer("/own", token);

        assertEquals(200, response.statusCode());
        assertEquals("own-user", response.body());
    }

    @Test
    void suiteProvidersStillSignUsersIn() {
        String idToken = spa.signIn(TestIdp.MARIA.subject()).getString("id_token");

        assertEquals(200, spa.getWithBearer("/protected", idToken).statusCode());
    }

    @Test
    void ownTenantDoesNotAcceptTokensOfOtherIssuers() {
        String token = ForgedToken.claiming("https://evil.example.com", "own-user", "own-client");

        assertEquals(401, spa.getWithBearer("/own", token).statusCode());
    }
}
