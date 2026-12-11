package com.github.andreytondo.oidcsuite.keycloak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class KeycloakLoginTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.KEYCLOAK);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "keycloak")
            .overrideConfigKey("quarkus.oidc-suite.providers.keycloak.enabled", "true");

    @Test
    void realmAndClientRolesBecomeRolesOfTheUser() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(0).subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("username=maria"), response.body());
        assertTrue(response.body().contains("roles=[admin, editor, user]"), response.body());
    }

    @Test
    void userWithoutClientRolesGetsOnlyTheRealmOnes() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(1).subject());

        assertTrue(response.body().contains("roles=[user]"), response.body());
    }
}
