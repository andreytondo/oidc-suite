package com.github.andreytondo.oidcsuite.okta;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;

import io.quarkus.test.QuarkusExtensionTest;

class OktaOptionsTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "okta")
            .overrideConfigKey("quarkus.oidc-suite.providers.okta.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.okta.groups-scope", "true")
            .overrideConfigKey("quarkus.oidc-suite.okta.offline-access", "true");

    @Test
    void theScopesAreAskedForWhenEnabled() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/okta/login")).toString();

        assertTrue(location.contains("groups"), location);
        assertTrue(location.contains("offline_access"), location);
    }
}
