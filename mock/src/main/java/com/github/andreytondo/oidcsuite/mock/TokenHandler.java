package com.github.andreytondo.oidcsuite.mock;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import io.vertx.core.Handler;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

/** Token endpoint for the {@code authorization_code} and {@code refresh_token} grants. */
final class TokenHandler implements Handler<RoutingContext> {

    private static final String BASIC_PREFIX = "Basic ";

    private final IdpContext context;

    TokenHandler(IdpContext context) {
        this.context = context;
    }

    @Override
    public void handle(RoutingContext ctx) {
        try {
            Responses.json(ctx, 200, exchange(ctx.request()));
        } catch (OAuthException e) {
            Responses.oauthError(ctx, e);
        }
    }

    private JsonObject exchange(HttpServerRequest request) {
        authenticateClient(request);
        return switch (String.valueOf(request.getParam("grant_type"))) {
            case "authorization_code" -> exchangeCode(request);
            case "refresh_token" -> refresh(request);
            default -> throw OAuthException.unsupportedGrantType(
                    "Only authorization_code and refresh_token are supported");
        };
    }

    private JsonObject exchangeCode(HttpServerRequest request) {
        AuthorizationGrant grant = context.grants().redeem(request.getParam("code"))
                .orElseThrow(() -> OAuthException.invalidGrant("Invalid or expired authorization code"));
        verify(grant, request);
        String refreshToken = context.config().profile().issuesRefreshTokens()
                ? context.grants().issueRefreshToken(grant.user(), grant.request().scope())
                : null;
        return tokenResponse(grant.user(), grant.request().scope(), grant.request().nonce(), refreshToken);
    }

    private JsonObject refresh(HttpServerRequest request) {
        String refreshToken = request.getParam("refresh_token");
        RefreshGrant grant = context.grants().findRefreshGrant(refreshToken)
                .orElseThrow(() -> OAuthException.invalidGrant("Invalid refresh token"));
        return tokenResponse(grant.user(), grant.scope(), null, refreshToken);
    }

    private void verify(AuthorizationGrant grant, HttpServerRequest request) {
        if (!grant.request().redirectUri().equals(request.getParam("redirect_uri"))) {
            throw OAuthException.invalidGrant("redirect_uri does not match the authorization request");
        }
        if (!Pkce.matches(request.getParam("code_verifier"), grant.request().codeChallenge())) {
            throw OAuthException.invalidGrant("PKCE verification failed");
        }
    }

    private JsonObject tokenResponse(MockUser user, String scope, String nonce, String refreshToken) {
        String accessToken = context.tokens().sign(accessTokenClaims(user, scope), context.config().tokenLifetime());
        context.grants().rememberAccessToken(accessToken, user);
        JsonObject response = new JsonObject()
                .put("access_token", accessToken)
                .put("token_type", "Bearer")
                .put("expires_in", context.config().tokenLifetime().toSeconds())
                .put("scope", scope)
                .put("id_token", context.tokens().sign(idTokenClaims(user, nonce), context.config().tokenLifetime()));
        if (refreshToken != null) {
            response.put("refresh_token", refreshToken);
        }
        return response;
    }

    private Map<String, Object> idTokenClaims(MockUser user, String nonce) {
        Map<String, Object> claims = new LinkedHashMap<>(context.config().profile().claimsFor(user));
        claims.put("iss", context.issuer().get());
        claims.put("aud", context.config().clientId());
        if (nonce != null) {
            claims.put("nonce", nonce);
        }
        return claims;
    }

    private Map<String, Object> accessTokenClaims(MockUser user, String scope) {
        return Map.of(
                "iss", context.issuer().get(),
                "sub", user.subject(),
                "aud", context.config().clientId(),
                "scope", scope);
    }

    private void authenticateClient(HttpServerRequest request) {
        String[] credentials = basicCredentials(request);
        String clientId = credentials != null ? credentials[0] : request.getParam("client_id");
        String clientSecret = credentials != null ? credentials[1] : request.getParam("client_secret");
        if (!matches(context.config().clientId(), clientId) || !matches(context.config().clientSecret(), clientSecret)) {
            throw OAuthException.invalidClient("Client authentication failed");
        }
    }

    private static String[] basicCredentials(HttpServerRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BASIC_PREFIX)) {
            return null;
        }
        String decoded = new String(Base64.getDecoder().decode(header.substring(BASIC_PREFIX.length())), UTF_8);
        String[] parts = decoded.split(":", 2);
        return parts.length == 2 ? parts : null;
    }

    private static boolean matches(String expected, String actual) {
        return actual != null
                && MessageDigest.isEqual(expected.getBytes(UTF_8), actual.getBytes(UTF_8));
    }
}
