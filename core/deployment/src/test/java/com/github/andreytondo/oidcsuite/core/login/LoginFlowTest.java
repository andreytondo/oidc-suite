package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.event.LoginSucceeded;

import io.quarkus.test.QuarkusExtensionTest;

class LoginFlowTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, EventRecorder.class, TestIdp.class,
                    Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "mock")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    @Inject
    EventRecorder recorder;

    @Test
    void anonymousRequestIsSentToTheDefaultProvider() {
        HttpResponse<String> response = new Browser().get(Browser.APP + "/protected");

        assertEquals(302, response.statusCode());
        assertTrue(Browser.locationOf(response).toString().startsWith(TestIdp.issuer() + "/authorize"));
    }

    @Test
    void signedInUserIsNormalizedFromTheProviderClaims() {
        HttpResponse<String> response = new Browser().signIn("/protected", TestIdp.MARIA.subject());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("provider=mock;subject=" + TestIdp.MARIA.subject()), response.body());
        assertTrue(response.body().contains("email=" + TestIdp.MARIA.email()), response.body());
    }

    @Test
    void sessionKeepsTheUserSignedIn() {
        Browser browser = new Browser();
        browser.signIn("/protected", TestIdp.MARIA.subject());

        assertEquals(200, browser.get(Browser.APP + "/protected").statusCode());
    }

    @Test
    void loginPublishesAnEventWithTheUser() {
        new Browser().signIn("/protected", TestIdp.JOAO.subject());

        OidcSuiteUser published = recorder.events().stream()
                .filter(LoginSucceeded.class::isInstance)
                .map(event -> ((LoginSucceeded) event).user())
                .filter(user -> user.subject().equals(TestIdp.JOAO.subject()))
                .findFirst()
                .orElseThrow();
        assertEquals("mock", published.provider());
    }
}
