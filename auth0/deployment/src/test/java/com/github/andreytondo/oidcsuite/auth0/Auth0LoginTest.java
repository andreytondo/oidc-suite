package com.github.andreytondo.oidcsuite.auth0;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class Auth0LoginTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.AUTH0);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "auth0")
            .overrideConfigKey("quarkus.oidc-suite.providers.auth0.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.auth0.roles-claim", "https://mock.example/roles")
            .overrideConfigKey("quarkus.oidc-suite.auth0.api-audience", "https://api.example");

    @Test
    void rolesComeFromTheNamespacedClaim() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(0).subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("roles=[admin, editor]"), response.body());
        assertTrue(response.body().contains("maria"), response.body());
    }

    @Test
    void aUserWithoutTheClaimHasNoRoles() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(1).subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("roles=[]"), response.body());
    }

    @Test
    void theApiAudienceTravelsInTheLogin() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/auth0/login")).toString();

        assertTrue(location.contains("audience=https%3A%2F%2Fapi.example"), location);
    }
}
