package com.github.andreytondo.oidcsuite.okta;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class OktaOrgServerUrlTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .overrideConfigKey("quarkus.oidc-suite.okta.domain", "https://dev-123456.okta.com/")
            .overrideConfigKey("quarkus.oidc-suite.okta.authorization-server", "org")
            .overrideConfigKey("quarkus.oidc-suite.providers.okta.client-id", "id")
            .overrideConfigKey("quarkus.oidc-suite.providers.okta.client-secret", "secret");

    @Inject
    OktaProvider provider;

    @Test
    void theOrganizationServerHasNoPath() {
        assertEquals("https://dev-123456.okta.com", provider.defaultAuthServerUrl().orElseThrow());
    }
}
