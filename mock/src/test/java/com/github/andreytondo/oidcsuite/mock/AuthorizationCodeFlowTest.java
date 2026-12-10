package com.github.andreytondo.oidcsuite.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.vertx.core.json.JsonObject;

class AuthorizationCodeFlowTest {

    private static RunningIdp running;

    private AuthorizationCodeFlow flow;
    private MockUser maria;

    @BeforeAll
    static void startIdp() {
        running = RunningIdp.start(MockProfile.GOVBR);
    }

    @AfterAll
    static void stopIdp() {
        running.close();
    }

    @BeforeEach
    void newRelyingParty() {
        flow = new AuthorizationCodeFlow(running);
        maria = running.config().users().getFirst();
    }

    @Test
    void discoveryAdvertisesTheEndpointsOfTheRunningServer() {
        JsonObject discovery = new JsonObject(flow.get(Paths.DISCOVERY).body());

        String issuer = running.idp().issuer();
        assertEquals(issuer, discovery.getString("issuer"));
        assertEquals(issuer + Paths.TOKEN, discovery.getString("token_endpoint"));
        assertEquals(issuer + Paths.JWKS, discovery.getString("jwks_uri"));
    }

    @Test
    void loginPageListsTheConfiguredUsers() {
        HttpResponse<String> page = flow.showLogin(flow.authorizationParams("s", "n"));

        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("Maria Ouro"));
        assertTrue(page.body().contains("João Bronze"));
    }

    @Test
    void completeFlowIssuesAnIdTokenVerifiableThroughTheJwks() throws Exception {
        String code = flow.authorizationCode(maria, "state-1", "nonce-1");

        HttpResponse<String> response = flow.exchange(flow.tokenParams(code));

        assertEquals(200, response.statusCode());
        JsonObject tokens = new JsonObject(response.body());
        assertEquals("Bearer", tokens.getString("token_type"));
        JsonObject claims = Jwts.verify(tokens.getString("id_token"), flow.jwks());
        assertEquals(running.idp().issuer(), claims.getString("iss"));
        assertEquals(running.config().clientId(), claims.getString("aud"));
        assertEquals("nonce-1", claims.getString("nonce"));
        assertEquals(maria.subject(), claims.getString("sub"));
        assertEquals(maria.email(), claims.getString("email"));
    }

    @Test
    void redirectCarriesTheStateBackToTheClient() {
        HttpResponse<String> response = flow.chooseUser(flow.authorizationParams("state-2", "n"), maria);

        String location = response.headers().firstValue("Location").orElseThrow();
        assertTrue(location.startsWith(AuthorizationCodeFlow.REDIRECT_URI + "?"));
        assertEquals("state-2", AuthorizationCodeFlow.queryOf(location).get("state"));
    }

    @Test
    void userInfoReturnsTheClaimsOfTheAccessTokenOwner() {
        String accessToken = flow.signIn(maria).getString("access_token");

        HttpResponse<String> response = flow.getWithBearer(Paths.USERINFO, accessToken);

        assertEquals(200, response.statusCode());
        assertEquals(maria.subject(), new JsonObject(response.body()).getString("sub"));
    }

    @Test
    void userInfoRejectsUnknownAccessTokens() {
        HttpResponse<String> response = flow.getWithBearer(Paths.USERINFO, "unknown");

        assertEquals(401, response.statusCode());
    }

    @Test
    void wrongPkceVerifierIsRejected() {
        String code = flow.authorizationCode(maria, "s", "n");
        Map<String, String> params = flow.tokenParams(code);
        params.put("code_verifier", "x".repeat(43));

        assertError(flow.exchange(params), 400, "invalid_grant");
    }

    @Test
    void wrongClientSecretIsRejected() {
        String code = flow.authorizationCode(maria, "s", "n");

        HttpResponse<String> response = flow.exchange(flow.tokenParams(code), running.config().clientId(), "wrong");

        assertError(response, 401, "invalid_client");
    }

    @Test
    void authorizationCodeCanBeRedeemedOnlyOnce() {
        Map<String, String> params = flow.tokenParams(flow.authorizationCode(maria, "s", "n"));

        assertEquals(200, flow.exchange(params).statusCode());
        assertError(flow.exchange(params), 400, "invalid_grant");
    }

    @Test
    void redirectUriMustMatchTheAuthorizationRequest() {
        Map<String, String> params = flow.tokenParams(flow.authorizationCode(maria, "s", "n"));
        params.put("redirect_uri", "http://localhost:8080/other");

        assertError(flow.exchange(params), 400, "invalid_grant");
    }

    @Test
    void unsupportedGrantTypeIsRejected() {
        Map<String, String> params = flow.tokenParams(flow.authorizationCode(maria, "s", "n"));
        params.put("grant_type", "password");

        assertError(flow.exchange(params), 400, "unsupported_grant_type");
    }

    @Test
    void unknownClientIsRejectedWithoutRedirecting() {
        Map<String, String> params = flow.authorizationParams("s", "n");
        params.put("client_id", "intruder");

        HttpResponse<String> response = flow.showLogin(params);

        assertEquals(400, response.statusCode());
        assertFalse(response.headers().firstValue("Location").isPresent());
    }

    @Test
    void authorizationRequestWithoutPkceIsRejected() {
        Map<String, String> params = flow.authorizationParams("s", "n");
        params.remove("code_challenge");

        assertEquals(400, flow.showLogin(params).statusCode());
    }

    @Test
    void logoutRedirectsBackWithTheState() {
        String target = "http://localhost:8080/bye";

        HttpResponse<String> response = flow.get(Paths.LOGOUT + "?post_logout_redirect_uri=" + target + "&state=abc");

        assertEquals(302, response.statusCode());
        assertEquals(target + "?state=abc", response.headers().firstValue("Location").orElseThrow());
    }

    private static void assertError(HttpResponse<String> response, int status, String error) {
        assertEquals(status, response.statusCode());
        assertEquals(error, new JsonObject(response.body()).getString("error"));
    }
}
