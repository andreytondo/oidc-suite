package com.github.andreytondo.oidcsuite.govbr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

/**
 * gov.br ID tokens live for about a minute and no refresh token comes with them, so a browser session ends
 * with the token and the citizen signs in again.
 */
class ShortSessionTest {

    private static final Duration TOKEN_LIFETIME = Duration.ofSeconds(3);
    private static final String CITIZEN = MockIdpConfig.defaults(MockProfile.GOVBR).users().getFirst().subject();

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "govbr")
            .overrideConfigKey("quarkus.oidc-suite.providers.govbr.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.dev-services.token-lifetime", TOKEN_LIFETIME.toString());

    @Test
    void citizenIsSentBackToGovBrOnceTheIdTokenExpired() throws InterruptedException {
        Browser browser = new Browser();
        assertEquals(200, browser.signIn("/citizen", CITIZEN).statusCode());

        Thread.sleep(TOKEN_LIFETIME.plusSeconds(1).toMillis());
        HttpResponse<String> afterExpiry = browser.get(Browser.APP + "/citizen");

        assertEquals(302, afterExpiry.statusCode());
        assertTrue(Browser.locationOf(afterExpiry).getPath().endsWith("/authorize"), afterExpiry.headers().toString());
    }
}
