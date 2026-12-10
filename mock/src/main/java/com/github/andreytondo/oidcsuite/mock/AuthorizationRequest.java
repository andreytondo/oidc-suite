package com.github.andreytondo.oidcsuite.mock;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.net.URI;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Map;

import io.vertx.core.http.HttpServerRequest;

/** The validated parameters of an authorization request. */
record AuthorizationRequest(String clientId, String redirectUri, String scope, String state, String nonce,
        String codeChallenge) {

    private static final String DEFAULT_SCOPE = "openid";

    static AuthorizationRequest parse(HttpServerRequest request, MockIdpConfig config) {
        if (!"code".equals(request.getParam("response_type"))) {
            throw OAuthException.invalidRequest("Only response_type=code is supported");
        }
        String clientId = required(request, "client_id");
        if (!clientId.equals(config.clientId())) {
            throw OAuthException.unauthorizedClient("Unknown client_id");
        }
        String redirectUri = required(request, "redirect_uri");
        if (!URI.create(redirectUri).isAbsolute()) {
            throw OAuthException.invalidRequest("redirect_uri must be absolute");
        }
        if (!"S256".equals(request.getParam("code_challenge_method"))) {
            throw OAuthException.invalidRequest("PKCE with code_challenge_method=S256 is required");
        }
        return new AuthorizationRequest(clientId, redirectUri,
                request.getParam("scope", DEFAULT_SCOPE),
                request.getParam("state"),
                request.getParam("nonce"),
                required(request, "code_challenge"));
    }

    Map<String, String> toFormFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("response_type", "code");
        fields.put("client_id", clientId);
        fields.put("redirect_uri", redirectUri);
        fields.put("scope", scope);
        fields.put("code_challenge", codeChallenge);
        fields.put("code_challenge_method", "S256");
        if (state != null) {
            fields.put("state", state);
        }
        if (nonce != null) {
            fields.put("nonce", nonce);
        }
        return fields;
    }

    String redirectUriWith(String code) {
        StringBuilder uri = new StringBuilder(redirectUri)
                .append(redirectUri.contains("?") ? '&' : '?')
                .append("code=").append(URLEncoder.encode(code, UTF_8));
        if (state != null) {
            uri.append("&state=").append(URLEncoder.encode(state, UTF_8));
        }
        return uri.toString();
    }

    private static String required(HttpServerRequest request, String name) {
        String value = request.getParam(name);
        if (value == null || value.isBlank()) {
            throw OAuthException.invalidRequest("Missing parameter: " + name);
        }
        return value;
    }
}
