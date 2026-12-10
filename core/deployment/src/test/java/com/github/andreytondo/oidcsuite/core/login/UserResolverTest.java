package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.event.LoginFailed;

import io.quarkus.test.QuarkusExtensionTest;

class UserResolverTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, EventRecorder.class, TestIdp.class,
                    Browser.class, HighPriorityResolver.class, LowPriorityResolver.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "mock")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    @Inject
    EventRecorder recorder;

    @Test
    void resolversRunInDescendingPriorityAndCanGrantRoles() {
        HttpResponse<String> response = new Browser().signIn("/protected", TestIdp.MARIA.subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("roles=[member]"), response.body());
        assertTrue(response.body().contains("trail=high,low"), response.body());
    }

    @Test
    void resolverCanRefuseTheLogin() {
        HttpResponse<String> response = new Browser().signIn("/protected", TestIdp.JOAO.subject());

        assertEquals(401, response.statusCode());
        assertTrue(recorder.events().contains(new LoginFailed("mock", LowPriorityResolver.DENIAL_REASON)));
    }
}
