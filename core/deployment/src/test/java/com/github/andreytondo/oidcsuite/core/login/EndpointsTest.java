package com.github.andreytondo.oidcsuite.core.login;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLEncoder;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

class EndpointsTest {

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "mock")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void providersListsTheLoginUrlOfEachProvider() {
        HttpResponse<String> response = new Browser().get(Browser.APP + "/auth/providers");

        JsonArray providers = new JsonArray(response.body());
        assertEquals(200, response.statusCode());
        assertEquals("mock", providers.getJsonObject(0).getString("id"));
        assertEquals("/auth/mock/login", providers.getJsonObject(0).getString("loginUrl"));
    }

    @Test
    void loginSendsTheUserBackToTheRequestedPath() {
        HttpResponse<String> response = new Browser().signIn("/auth/mock/login?redirect=/protected",
                TestIdp.MARIA.subject());

        assertEquals("/protected", response.uri().getPath());
        assertEquals(200, response.statusCode());
    }

    @Test
    void loginIgnoresRedirectsToOtherSites() {
        for (String evil : new String[] { "https://evil.example/x", "//evil.example/x", "/\\evil.example" }) {
            HttpResponse<String> response = new Browser().signIn("/auth/mock/login?redirect=" + URLEncoder.encode(evil, UTF_8),
                    TestIdp.MARIA.subject());

            assertEquals("localhost", response.uri().getHost(), evil);
            assertEquals("/", response.uri().getPath(), evil);
        }
    }

    @Test
    void authorizationCodeIsTradedForTheUser() {
        JsonObject body = spa.signIn(TestIdp.MARIA.subject());

        assertEquals(TestIdp.MARIA.subject(), body.getJsonObject("user").getString("subject"));
        assertEquals("mock", body.getJsonObject("user").getString("provider"));
        assertTrue(body.containsKey("id_token"));
        assertTrue(body.containsKey("access_token"));
    }

    @Test
    void idTokenReturnedByTheTokenEndpointWorksAsBearer() {
        String idToken = spa.signIn(TestIdp.MARIA.subject()).getString("id_token");

        HttpResponse<String> response = spa.getWithBearer("/protected", idToken);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("subject=" + TestIdp.MARIA.subject()), response.body());
    }

    @Test
    void idTokenCanBeSentDirectly() {
        String idToken = spa.signIn(TestIdp.JOAO.subject()).getString("id_token");

        HttpResponse<String> response = spa.postToken(new JsonObject().put("id_token", idToken).encode());

        assertEquals(200, response.statusCode());
        assertEquals(TestIdp.JOAO.subject(),
                new JsonObject(response.body()).getJsonObject("user").getString("subject"));
    }

    @Test
    void usedCodeIsRejected() {
        String code = spa.authorizationCode(TestIdp.MARIA.subject());
        assertEquals(200, spa.exchange(code, Spa.VERIFIER).statusCode());

        HttpResponse<String> reused = spa.exchange(code, Spa.VERIFIER);

        assertEquals(401, reused.statusCode());
        assertEquals("application/problem+json", reused.headers().firstValue("Content-Type").orElseThrow());
    }

    @Test
    void wrongVerifierIsRejected() {
        String code = spa.authorizationCode(TestIdp.MARIA.subject());

        assertEquals(401, spa.exchange(code, "another-verifier-that-is-long-enough-0123456789abcdef").statusCode());
    }

    @Test
    void forgedIdTokenIsRejected() {
        HttpResponse<String> response = spa.postToken(new JsonObject().put("id_token", "e30.e30.e30").encode());

        assertEquals(401, response.statusCode());
    }

    @Test
    void tokenRequestWithoutCredentialsIsABadRequest() {
        assertEquals(400, spa.postToken("{}").statusCode());
        assertEquals(400, spa.postToken("not json").statusCode());
    }

    @Test
    void meReturnsTheSignedInUser() {
        Browser browser = new Browser();
        browser.signIn("/protected", TestIdp.MARIA.subject());

        HttpResponse<String> response = browser.get(Browser.APP + "/auth/me");

        assertEquals(200, response.statusCode());
        assertEquals(TestIdp.MARIA.subject(), new JsonObject(response.body()).getString("subject"));
    }

    @Test
    void meWithoutSessionIsUnauthorizedInsteadOfRedirecting() {
        HttpResponse<String> response = new Browser().get(Browser.APP + "/auth/me");

        assertEquals(401, response.statusCode());
    }

    @Test
    void logoutEndsTheSession() {
        Browser browser = new Browser();
        browser.signIn("/protected", TestIdp.MARIA.subject());

        browser.get(Browser.APP + "/auth/mock/logout");

        assertEquals(401, browser.get(Browser.APP + "/auth/me").statusCode());
    }
}
