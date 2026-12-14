package com.github.andreytondo.oidcsuite.core.login;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import io.vertx.core.json.JsonObject;

/** What a single-page application does by itself: runs the authorization code flow with PKCE and calls the app. */
final class Spa {

    static final String REDIRECT_URI = "http://localhost:3000/callback";
    static final String VERIFIER = "a-code-verifier-that-is-long-enough-to-be-valid-0123456789";

    private final com.github.andreytondo.oidcsuite.mock.MockIdpConfig idp;
    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    Spa() {
        this(TestIdp.CONFIG);
    }

    Spa(com.github.andreytondo.oidcsuite.mock.MockIdpConfig idp) {
        this.idp = idp;
    }

    /** Signs {@code subject} in at the provider and returns the authorization code it issued. */
    String authorizationCode(String subject) {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("client_id", idp.clientId());
        form.put("redirect_uri", REDIRECT_URI);
        form.put("response_type", "code");
        form.put("scope", "openid email profile");
        form.put("state", "state");
        form.put("nonce", "nonce");
        form.put("code_challenge", challengeOf(VERIFIER));
        form.put("code_challenge_method", "S256");
        form.put("user", subject);
        HttpResponse<String> redirect = send(HttpRequest.newBuilder(URI.create(TestIdp.issuer() + "/authorize"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(encode(form))).build());
        return queryParam(Browser.locationOf(redirect), "code");
    }

    HttpResponse<String> postToken(String json) {
        return send(HttpRequest.newBuilder(URI.create(Browser.APP + "/auth/mock/token"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    HttpResponse<String> postRaw(String path, String json) {
        return send(HttpRequest.newBuilder(URI.create(Browser.APP + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    HttpResponse<String> refresh(String refreshToken) {
        return send(HttpRequest.newBuilder(URI.create(Browser.APP + "/auth/mock/refresh"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(new JsonObject().put("refresh_token", refreshToken).encode()))
                .build());
    }

    HttpResponse<String> exchange(String code, String verifier) {
        return postToken(new JsonObject().put("code", code).put("code_verifier", verifier)
                .put("redirect_uri", REDIRECT_URI).encode());
    }

    HttpResponse<String> getWithBearer(String path, String token) {
        return send(HttpRequest.newBuilder(URI.create(Browser.APP + path))
                .header("Authorization", "Bearer " + token).GET().build());
    }

    HttpResponse<String> postWithBearer(String path, String token) {
        return send(HttpRequest.newBuilder(URI.create(Browser.APP + path))
                .header("Authorization", "Bearer " + token).POST(HttpRequest.BodyPublishers.noBody()).build());
    }

    HttpResponse<String> get(String path) {
        return send(HttpRequest.newBuilder(URI.create(Browser.APP + path)).GET().build());
    }

    /** Signs {@code subject} in with the code flow and returns the body of the token endpoint response. */
    JsonObject signIn(String subject) {
        return new JsonObject(exchange(authorizationCode(subject), VERIFIER).body());
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static String challengeOf(String verifier) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String queryParam(URI uri, String name) {
        for (String pair : uri.getRawQuery().split("&")) {
            String[] keyAndValue = pair.split("=", 2);
            if (keyAndValue[0].equals(name)) {
                return URLDecoder.decode(keyAndValue[1], UTF_8);
            }
        }
        throw new IllegalArgumentException("No " + name + " in " + uri);
    }

    private static String encode(Map<String, String> params) {
        return params.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), UTF_8) + "=" + URLEncoder.encode(entry.getValue(), UTF_8))
                .collect(Collectors.joining("&"));
    }
}
