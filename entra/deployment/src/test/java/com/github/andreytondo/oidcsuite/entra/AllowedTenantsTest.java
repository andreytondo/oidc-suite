package com.github.andreytondo.oidcsuite.entra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class AllowedTenantsTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.ENTRA);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "entra")
            .overrideConfigKey("quarkus.oidc-suite.providers.entra.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.entra.allowed-tenants", "11111111-1111-1111-1111-111111111111");

    @Test
    void accountsOfAnAllowedTenantSignIn() {
        assertEquals(200, new Browser().signIn("/me", MOCK.users().get(0).subject()).statusCode());
    }

    @Test
    void accountsOfOtherTenantsAreRefused() {
        assertEquals(401, new Browser().signIn("/me", MOCK.users().get(1).subject()).statusCode());
    }
}
