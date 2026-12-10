package com.github.andreytondo.oidcsuite.google;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class HostedDomainTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.GOOGLE);
    private static final String WORKSPACE_USER = MOCK.users().get(0).subject();
    private static final String PERSONAL_USER = MOCK.users().get(1).subject();

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "google")
            .overrideConfigKey("quarkus.oidc-suite.providers.google.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.google.hosted-domains", "example.com");

    @Test
    void accountsOfTheAllowedDomainSignIn() {
        assertEquals(200, new Browser().signIn("/me", WORKSPACE_USER).statusCode());
    }

    @Test
    void accountsWithoutTheDomainAreRefused() {
        assertEquals(401, new Browser().signIn("/me", PERSONAL_USER).statusCode());
    }

    @Test
    void loginHintsTheDomainToGoogle() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/google/login")).toString();

        assertTrue(location.contains("hd=example.com"), location);
    }
}
