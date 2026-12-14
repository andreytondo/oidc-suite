package com.github.andreytondo.oidcsuite.core.login;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class BackChannelLogoutTest {

    private static final String EVENT = "http://schemas.openid.net/event/backchannel-logout";

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class,
                    HighPriorityResolver.class))
            .overrideConfigKey("quarkus.oidc-suite.credential.mode", "app-jwt")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void theProvidersLogoutRevokesTheApplicationTokensOfThatUserOnly() throws Exception {
        String maria = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        String mariaAgain = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        String joao = spa.signIn(TestIdp.JOAO.subject()).getString("access_token");
        assertEquals(200, spa.getWithBearer("/protected", maria).statusCode());

        assertEquals(200, post(logoutToken(TestIdp.MARIA.subject(), Map.of())).statusCode());

        assertEquals(401, spa.getWithBearer("/protected", maria).statusCode());
        assertEquals(401, spa.getWithBearer("/protected", mariaAgain).statusCode());
        assertEquals(200, spa.getWithBearer("/protected", joao).statusCode());
    }

    @Test
    void aLogoutTokenWorksOnlyOnce() throws Exception {
        String token = logoutToken(TestIdp.JOAO.subject(), Map.of());

        assertEquals(200, post(token).statusCode());
        assertEquals(400, post(token).statusCode());
    }

    @Test
    void aTokenSignedByAnotherPartyIsRefused() throws Exception {
        String token = logoutToken(TestIdp.JOAO.subject(), Map.of());
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), UTF_8).replace(TestIdp.JOAO.subject(),
                TestIdp.MARIA.subject());
        String forged = parts[0] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(UTF_8))
                + "." + parts[2];

        assertEquals(400, post(forged).statusCode());
    }

    @Test
    void aLogoutTokenThatNeedsNoSignatureIsRefused() throws Exception {
        String[] parts = logoutToken(TestIdp.MARIA.subject(), Map.of()).split("\\.");
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(UTF_8));

        assertEquals(400, post(header + "." + parts[1] + ".").statusCode());
        assertEquals(400, post(header + "." + parts[1]).statusCode());
    }

    @Test
    void aLogoutTokenKeyedWithTheClientSecretIsRefused() throws Exception {
        String[] parts = logoutToken(TestIdp.MARIA.subject(), Map.of()).split("\\.");
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"HS256\"}".getBytes(UTF_8));
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(TestIdp.CONFIG.clientSecret().getBytes(UTF_8), "HmacSHA256"));
        String signature = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal((header + "." + parts[1]).getBytes(UTF_8)));

        assertEquals(400, post(header + "." + parts[1] + "." + signature).statusCode());
    }

    @Test
    void anOversizedBodyIsRefused() throws Exception {
        assertEquals(413, send("/auth/mock/backchannel-logout", "logout_token=" + "x".repeat(64 * 1024)).statusCode());
    }

    @Test
    void anIdTokenIsNotALogoutToken() throws Exception {
        assertEquals(400, post(IDP.idToken(TestIdp.MARIA, TestIdp.issuer())).statusCode());
    }

    @Test
    void aLogoutTokenWithANonceIsRefused() throws Exception {
        assertEquals(400, post(logoutToken(TestIdp.MARIA.subject(), Map.of("nonce", "n"))).statusCode());
    }

    @Test
    void aLogoutTokenForAnotherClientIsRefused() throws Exception {
        assertEquals(400, post(logoutToken(TestIdp.MARIA.subject(), Map.of("aud", "someone-else"))).statusCode());
    }

    @Test
    void aLogoutTokenFromAnotherIssuerIsRefused() throws Exception {
        assertEquals(400, post(logoutToken(TestIdp.MARIA.subject(), Map.of("iss", "https://evil.example"))).statusCode());
    }

    @Test
    void aMissingTokenAndAnUnknownProviderAreRefused() throws Exception {
        assertEquals(400, send("/auth/mock/backchannel-logout", "").statusCode());
        assertEquals(404, send("/auth/nobody/backchannel-logout", "logout_token=x").statusCode());
    }

    private static String logoutToken(String subject, Map<String, Object> overrides) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("iss", TestIdp.issuer());
        claims.put("aud", TestIdp.CONFIG.clientId());
        claims.put("sub", subject);
        claims.put("events", Map.of(EVENT, Map.of()));
        claims.putAll(overrides);
        return IDP.sign(claims);
    }

    private static HttpResponse<String> post(String logoutToken) throws IOException, InterruptedException {
        return send("/auth/mock/backchannel-logout", "logout_token=" + URLEncoder.encode(logoutToken, UTF_8));
    }

    private static HttpResponse<String> send(String path, String form) throws IOException, InterruptedException {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(Browser.APP + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
