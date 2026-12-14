package com.github.andreytondo.oidcsuite.entra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

/** {@code tenant=organizations} leaves personal accounts out. */
class TenantKindTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.ENTRA);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "entra")
            .overrideConfigKey("quarkus.oidc-suite.providers.entra.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.entra.tenant", "organizations");

    @Test
    void workAccountsSignIn() {
        assertEquals(200, new Browser().signIn("/me", MOCK.users().get(0).subject()).statusCode());
        assertEquals(200, new Browser().signIn("/me", MOCK.users().get(1).subject()).statusCode());
    }

    @Test
    void personalAccountsAreRefused() {
        assertEquals(401, new Browser().signIn("/me", MOCK.users().get(2).subject()).statusCode());
    }
}
