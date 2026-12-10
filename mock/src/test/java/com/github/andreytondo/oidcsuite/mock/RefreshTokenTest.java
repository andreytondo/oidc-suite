package com.github.andreytondo.oidcsuite.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.net.http.HttpResponse;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.vertx.core.json.JsonObject;

class RefreshTokenTest {

    private RunningIdp running;
    private AuthorizationCodeFlow flow;
    private MockUser maria;

    @BeforeEach
    void start() throws Exception {
        running = RunningIdp.start(MockProfile.GOOGLE);
        flow = new AuthorizationCodeFlow(running);
        maria = running.config().users().getFirst();
    }

    @AfterEach
    void stop() throws Exception {
        running.close();
    }

    @Test
    void refreshTokenIsIssuedWithTheCodeGrant() {
        assertNotNull(flow.signIn(maria).getString("refresh_token"));
    }

    @Test
    void refreshTokenGivesNewTokensForTheSameUser() throws Exception {
        String refreshToken = flow.signIn(maria).getString("refresh_token");

        HttpResponse<String> response = flow.exchange(Map.of("grant_type", "refresh_token", "refresh_token", refreshToken));

        assertEquals(200, response.statusCode());
        JsonObject refreshed = new JsonObject(response.body());
        assertEquals(maria.subject(), Jwts.verify(refreshed.getString("id_token"), flow.jwks()).getString("sub"));
        assertEquals(refreshToken, refreshed.getString("refresh_token"));
    }

    @Test
    void unknownRefreshTokenIsRejected() {
        HttpResponse<String> response = flow.exchange(Map.of("grant_type", "refresh_token", "refresh_token", "nope"));

        assertEquals(400, response.statusCode());
        assertEquals("invalid_grant", new JsonObject(response.body()).getString("error"));
    }

    @Test
    void signedIdTokenCanCarryAnotherIssuer() throws Exception {
        String token = running.idp().idToken(maria, "accounts.google.com");

        assertEquals("accounts.google.com", Jwts.verify(token, flow.jwks()).getString("iss"));
    }
}
