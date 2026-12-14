package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class BackChannelRateLimitTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "demo")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.scopes", "openid,email,profile")
            .overrideConfigKey("quarkus.oidc-suite.credential.mode", "app-jwt")
            .overrideConfigKey("quarkus.oidc-suite.endpoints.backchannel-logout.rate-limit.requests", "2");

    @Test
    void requestsBeyondTheLimitAreTurnedAway() throws Exception {
        assertEquals(400, post().statusCode());
        assertEquals(400, post().statusCode());

        HttpResponse<String> limited = post();
        assertEquals(429, limited.statusCode());
        assertNotNull(limited.headers().firstValue("Retry-After").orElse(null));
    }

    private static HttpResponse<String> post() throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(Browser.APP + "/auth/demo/backchannel-logout"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("")).build(), HttpResponse.BodyHandlers.ofString());
    }
}
