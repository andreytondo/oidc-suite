package com.github.andreytondo.oidcsuite.auth0;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class Auth0UrlTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .overrideConfigKey("quarkus.oidc-suite.auth0.domain", "minha-empresa.us.auth0.com")
            .overrideConfigKey("quarkus.oidc-suite.providers.auth0.client-id", "id")
            .overrideConfigKey("quarkus.oidc-suite.providers.auth0.client-secret", "secret");

    @Inject
    Auth0Provider provider;

    @Test
    void theDomainGivesTheServerUrl() {
        assertEquals("https://minha-empresa.us.auth0.com", provider.defaultAuthServerUrl().orElseThrow());
    }

    @Test
    void theIssuerWithItsTrailingSlashIsAccepted() {
        assertTrue(provider.acceptsIssuer("https://minha-empresa.us.auth0.com/"));
        assertFalse(provider.acceptsIssuer("https://outra.us.auth0.com/"));
    }
}
