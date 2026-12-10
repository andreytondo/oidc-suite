package com.github.andreytondo.oidcsuite.google;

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

class GoogleLoginTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.GOOGLE);
    private static final String WORKSPACE_USER = MOCK.users().get(0).subject();

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "google")
            .overrideConfigKey("quarkus.oidc-suite.providers.google.enabled", "true");

    @Test
    void signsInAndExposesTheHostedDomain() {
        HttpResponse<String> response = new Browser().signIn("/me", WORKSPACE_USER);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("subject=" + WORKSPACE_USER), response.body());
        assertTrue(response.body().contains("hd=example.com"), response.body());
    }

    @Test
    void authorizationRequestDoesNotAskForOfflineAccessByDefault() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/google/login")).toString();

        assertFalse(location.contains("access_type"), location);
    }
}
