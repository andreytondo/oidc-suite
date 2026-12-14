package com.github.andreytondo.oidcsuite.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class HealthDownTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withEmptyApplication()
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "demo")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.auth-server-url", "http://localhost:1/realms/none")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.client-id", "x")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.credentials.secret", "x")
            .overrideConfigKey("quarkus.oidc.devservices.enabled", "false");

    @Test
    void anUnreachableProviderIsDown() throws Exception {
        var response = java.net.http.HttpClient.newHttpClient().send(
                java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:8081/q/health/group/oidc-suite"))
                        .GET().build(),
                java.net.http.HttpResponse.BodyHandlers.ofString());
        assertEquals(503, response.statusCode(), response.body());
    }
}
