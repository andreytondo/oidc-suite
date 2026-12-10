package com.github.andreytondo.oidcsuite.mock;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import io.vertx.core.json.JsonObject;

/** Plays the relying party: drives the authorization, token and userinfo endpoints over real HTTP. */
final class AuthorizationCodeFlow {

    static final String REDIRECT_URI = "http://localhost:8080/callback";

    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    private final MockIdp idp;
    private final MockIdpConfig config;
    private final String verifier = randomVerifier();

    AuthorizationCodeFlow(RunningIdp running) {
        this.idp = running.idp();
        this.config = running.config();
    }

    Map<String, String> authorizationParams(String state, String nonce) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("response_type", "code");
        params.put("client_id", config.clientId());
        params.put("redirect_uri", REDIRECT_URI);
        params.put("scope", "openid email profile");
        params.put("state", state);
        params.put("nonce", nonce);
        params.put("code_challenge", Pkce.challengeFor(verifier));
        params.put("code_challenge_method", "S256");
        return params;
    }

    Map<String, String> tokenParams(String code) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("grant_type", "authorization_code");
        params.put("code", code);
        params.put("redirect_uri", REDIRECT_URI);
        params.put("code_verifier", verifier);
        return params;
    }

    HttpResponse<String> showLogin(Map<String, String> params) {
        return send(HttpRequest.newBuilder(idp(Paths.AUTHORIZE + "?" + encode(params))).GET());
    }

    HttpResponse<String> chooseUser(Map<String, String> params, MockUser user) {
        Map<String, String> form = new LinkedHashMap<>(params);
        form.put("user", user.subject());
        return send(post(Paths.AUTHORIZE, form));
    }

    String authorizationCode(MockUser user, String state, String nonce) {
        HttpResponse<String> response = chooseUser(authorizationParams(state, nonce), user);
        assertEquals(302, response.statusCode());
        return queryOf(response.headers().firstValue("Location").orElseThrow()).get("code");
    }

    HttpResponse<String> exchange(Map<String, String> params) {
        return exchange(params, config.clientId(), config.clientSecret());
    }

    HttpResponse<String> exchange(Map<String, String> params, String clientId, String clientSecret) {
        String basic = Base64.getEncoder().encodeToString((clientId + ":" + clientSecret).getBytes(UTF_8));
        return send(post(Paths.TOKEN, params).header("Authorization", "Basic " + basic));
    }

    JsonObject signIn(MockUser user) {
        HttpResponse<String> response = exchange(tokenParams(authorizationCode(user, "state", "nonce")));
        assertEquals(200, response.statusCode());
        return new JsonObject(response.body());
    }

    JsonObject jwks() {
        return new JsonObject(send(HttpRequest.newBuilder(idp(Paths.JWKS)).GET()).body());
    }

    HttpResponse<String> get(String path) {
        return send(HttpRequest.newBuilder(idp(path)).GET());
    }

    HttpResponse<String> getWithBearer(String path, String accessToken) {
        return send(HttpRequest.newBuilder(idp(path)).header("Authorization", "Bearer " + accessToken).GET());
    }

    static Map<String, String> queryOf(String uri) {
        return Arrays.stream(URI.create(uri).getRawQuery().split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(pair -> pair[0], pair -> URLDecoder.decode(pair[1], UTF_8)));
    }

    private HttpRequest.Builder post(String path, Map<String, String> form) {
        return HttpRequest.newBuilder(idp(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(encode(form)));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) {
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private URI idp(String path) {
        return URI.create(idp.issuer() + path);
    }

    private static String encode(Map<String, String> params) {
        return params.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), UTF_8) + "=" + URLEncoder.encode(entry.getValue(), UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static String randomVerifier() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
