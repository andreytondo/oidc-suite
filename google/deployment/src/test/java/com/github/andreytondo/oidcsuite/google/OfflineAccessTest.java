package com.github.andreytondo.oidcsuite.google;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;

import io.quarkus.test.QuarkusExtensionTest;

class OfflineAccessTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "google")
            .overrideConfigKey("quarkus.oidc-suite.providers.google.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.google.offline-access", "true");

    @Test
    void authorizationRequestAsksForARefreshToken() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/google/login")).toString();

        assertTrue(location.contains("access_type=offline"), location);
        assertTrue(location.contains("prompt=consent"), location);
    }
}
