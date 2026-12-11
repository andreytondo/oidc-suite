package com.github.andreytondo.oidcsuite.entra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class EntraLoginTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.ENTRA);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "entra")
            .overrideConfigKey("quarkus.oidc-suite.providers.entra.enabled", "true");

    @Test
    void signsInAndExposesTenantAndAppRoles() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(0).subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("tid=11111111-1111-1111-1111-111111111111"), response.body());
        assertTrue(response.body().contains("Admin"), response.body());
    }

    @Test
    void anyTenantMaySignInToAMultiTenantApplication() {
        assertEquals(200, new Browser().signIn("/me", MOCK.users().get(1).subject()).statusCode());
    }

    @Test
    void offlineAccessIsNotAskedForByDefault() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/entra/login")).toString();

        assertFalse(location.contains("offline_access"), location);
    }
}
