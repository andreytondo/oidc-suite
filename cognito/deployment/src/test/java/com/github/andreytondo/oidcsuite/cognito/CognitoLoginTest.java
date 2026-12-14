package com.github.andreytondo.oidcsuite.cognito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class CognitoLoginTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.COGNITO);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "cognito")
            .overrideConfigKey("quarkus.oidc-suite.providers.cognito.enabled", "true");

    @Test
    void groupsBecomeRolesAndCustomAttributesBecomeAttributes() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(0).subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("acme"), response.body());
        assertTrue(response.body().contains("roles=[admins, users]"), response.body());
    }

    @Test
    void aUserWithoutGroupsHasNoRoles() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(1).subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("roles=[]"), response.body());
    }
}
