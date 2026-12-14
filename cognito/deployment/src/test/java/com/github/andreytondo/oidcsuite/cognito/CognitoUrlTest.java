package com.github.andreytondo.oidcsuite.cognito;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class CognitoUrlTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .overrideConfigKey("quarkus.oidc-suite.cognito.region", "sa-east-1")
            .overrideConfigKey("quarkus.oidc-suite.cognito.user-pool-id", "sa-east-1_AbCdEfGhI")
            .overrideConfigKey("quarkus.oidc-suite.providers.cognito.client-id", "id")
            .overrideConfigKey("quarkus.oidc-suite.providers.cognito.client-secret", "secret");

    @Inject
    CognitoProvider provider;

    @Test
    void regionAndPoolGiveTheServerUrl() {
        assertEquals("https://cognito-idp.sa-east-1.amazonaws.com/sa-east-1_AbCdEfGhI",
                provider.defaultAuthServerUrl().orElseThrow());
    }
}
