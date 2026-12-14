package com.github.andreytondo.oidcsuite.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class HealthTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withEmptyApplication()
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "demo")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.scopes", "openid,email,profile");

    @Test
    void theMockProviderIsUp() throws Exception {
        HttpResponse<String> response = get("/q/health/group/oidc-suite");
        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.body().contains("\"demo\""), response.body());
    }

    static HttpResponse<String> get(String path) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:8081" + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
