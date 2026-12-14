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

/** When Graph cannot answer, the user still signs in, without the groups it could not list. */
class GroupOverageUnavailableTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.ENTRA);

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "entra")
            .overrideConfigKey("quarkus.oidc-suite.providers.entra.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.entra.graph.url", "http://localhost:1")
            .overrideConfigKey("quarkus.oidc-suite.entra.graph.timeout", "PT1S");

    @Test
    void theUserSignsInWithoutGroups() {
        HttpResponse<String> response = new Browser().signIn("/me", MOCK.users().get(4).subject());

        assertEquals(200, response.statusCode());
        assertFalse(response.body().contains("33333333"), response.body());
        assertTrue(response.body().contains("overage=true"), response.body());
    }
}
