package com.github.andreytondo.oidcsuite.google;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.core.login.TestIdp;
import com.github.andreytondo.oidcsuite.mock.MockProfile;
import com.github.andreytondo.oidcsuite.mock.MockUser;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonObject;

/** A credential from Google Identity Services reaches the backend as an ID token, with either issuer spelling. */
class IdentityServicesTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp(MockProfile.GOOGLE);

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class, TestIdp.class))
            .overrideConfigKey("quarkus.oidc-suite.providers.google.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.google.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.google.client-secret", TestIdp.CONFIG.clientSecret());

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void credentialWithTheBareIssuerIsAccepted() {
        HttpResponse<String> response = post(IDP.idToken(maria(), "accounts.google.com"));

        assertEquals(200, response.statusCode(), response.body());
        assertEquals(maria().subject(), new JsonObject(response.body()).getJsonObject("user").getString("subject"));
    }

    @Test
    void credentialWithTheSchemeIssuerIsAccepted() {
        assertEquals(200, post(IDP.idToken(maria(), "https://accounts.google.com")).statusCode());
    }

    @Test
    void credentialFromAnotherIssuerIsRefused() {
        assertEquals(401, post(IDP.idToken(maria(), "https://evil.example")).statusCode());
    }

    private MockUser maria() {
        return IDP.config().users().getFirst();
    }

    private HttpResponse<String> post(String idToken) {
        try {
            return http.send(HttpRequest.newBuilder(URI.create(Browser.APP + "/auth/google/token"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(new JsonObject().put("id_token", idToken).encode()))
                    .build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
