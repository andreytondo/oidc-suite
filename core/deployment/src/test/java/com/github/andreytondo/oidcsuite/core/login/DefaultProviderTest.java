package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

/** A {@code default-provider} claims every request the suite cannot tie to a provider otherwise. */
class DefaultProviderTest {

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
            .overrideConfigKey("quarkus.oidc.token.issuer", CoexistenceTest.OWN_ISSUER)
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "mock")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void ownTenantIsNotReachedWhileADefaultProviderIsSet() {
        String token = ForgedToken.claiming(CoexistenceTest.OWN_ISSUER, "own-user", "own-client");

        assertEquals(401, spa.getWithBearer("/own", token).statusCode());
    }
}
