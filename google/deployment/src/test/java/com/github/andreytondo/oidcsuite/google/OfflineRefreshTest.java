package com.github.andreytondo.oidcsuite.google;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

/** With offline access, a session outlives the ID token: the refresh token buys a new one. */
class OfflineRefreshTest {

    private static final Duration TOKEN_LIFETIME = Duration.ofSeconds(3);
    private static final String USER = MockIdpConfig.defaults(MockProfile.GOOGLE).users().getFirst().subject();

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class, RefreshRecorder.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "google")
            .overrideConfigKey("quarkus.oidc-suite.providers.google.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.google.offline-access", "true")
            .overrideConfigKey("quarkus.oidc-suite.dev-services.token-lifetime", TOKEN_LIFETIME.toString());

    @Inject
    RefreshRecorder refreshes;

    @Test
    void expiredSessionIsRenewedWithTheRefreshToken() throws InterruptedException {
        Browser browser = new Browser();
        assertEquals(200, browser.signIn("/me", USER).statusCode());

        Thread.sleep(TOKEN_LIFETIME.plusSeconds(1).toMillis());
        HttpResponse<String> afterExpiry = browser.get(Browser.APP + "/me");

        assertEquals(200, afterExpiry.statusCode());
        assertTrue(afterExpiry.body().contains("subject=" + USER), afterExpiry.body());
        assertEquals(List.of("google"), refreshes.providers());
    }
}
