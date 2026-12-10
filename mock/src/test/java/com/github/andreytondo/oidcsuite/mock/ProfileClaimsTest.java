package com.github.andreytondo.oidcsuite.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.vertx.core.json.JsonObject;

class ProfileClaimsTest {

    @Test
    void govBrIdentifiesCitizensByCpf() throws Exception {
        try (RunningIdp running = RunningIdp.start(MockProfile.GOVBR)) {
            AuthorizationCodeFlow flow = new AuthorizationCodeFlow(running);
            MockUser maria = running.config().users().getFirst();

            JsonObject claims = Jwts.verify(flow.signIn(maria).getString("id_token"), flow.jwks());

            assertTrue(claims.getString("sub").matches("\\d{11}"));
            assertEquals("Maria Ouro", claims.getString("name"));
            assertEquals("passwd", claims.getJsonArray("amr").getString(0));
        }
    }

    @Test
    void googleAddsEmailVerifiedAndHostedDomain() throws Exception {
        try (RunningIdp running = RunningIdp.start(MockProfile.GOOGLE)) {
            AuthorizationCodeFlow flow = new AuthorizationCodeFlow(running);
            MockUser workspaceUser = running.config().users().getFirst();

            JsonObject claims = Jwts.verify(flow.signIn(workspaceUser).getString("id_token"), flow.jwks());

            assertEquals(true, claims.getBoolean("email_verified"));
            assertEquals("example.com", claims.getString("hd"));
        }
    }
}
