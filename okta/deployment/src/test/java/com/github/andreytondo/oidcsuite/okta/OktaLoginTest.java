package com.github.andreytondo.oidcsuite.okta;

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

class OktaLoginTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.OKTA);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "okta")
            .overrideConfigKey("quarkus.oidc-suite.providers.okta.enabled", "true");

    @Test
    void groupsBecomeRolesAndTheUserNameIsKept() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(0).subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("maria@example.com"), response.body());
        assertTrue(response.body().contains("roles=[Admins, Everyone]"), response.body());
    }

    @Test
    void theGroupsScopeAndOfflineAccessAreNotAskedForByDefault() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/okta/login")).toString();

        assertFalse(location.contains("groups"), location);
        assertFalse(location.contains("offline_access"), location);
    }
}
