package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class DevServicesTest {

    @RegisterExtension
    @Order(1)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "demo")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.scopes", "openid,email,profile");

    @Test
    void providerWithoutCredentialsSignsInAgainstTheFakeProvider() {
        String subject = MockIdpConfig.defaults(MockProfile.GOOGLE).users().get(0).subject();

        HttpResponse<String> response = new Browser().signIn("/protected", subject);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("provider=demo;subject=" + subject), response.body());
    }
}
