package com.github.andreytondo.oidcsuite.core.runtime;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.MessageDigest;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.event.LoginSucceeded;
import com.github.andreytondo.oidcsuite.core.event.TokensRefreshed;
import com.github.andreytondo.oidcsuite.core.runtime.CodeExchange.ExchangeFailedException;

import io.quarkus.oidc.AccessTokenCredential;
import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.quarkus.vertx.http.runtime.security.HttpSecurityUtils;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.json.DecodeException;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

/**
 * Signs a user in from tokens the front end obtained on its own: either an ID token, or an authorization
 * code that is traded here. The token goes through the regular {@code quarkus-oidc} verification and the
 * suite's augmentor, exactly like a bearer request.
 */
final class TokenHandler implements Handler<RoutingContext> {

    private record Tokens(String idToken, String accessToken, Long expiresIn, String refreshToken, boolean submitted) {
    }

    private final String rootPath;
    private final ProviderRegistry providers;
    private final CodeExchange exchange;
    private final IdentityProviderManager identities;
    private final AppJwt appJwt;
    private final boolean refreshing;
    private final boolean nonceRequired;
    private final Observers observers;
    private final OidcSuiteEvents events;

    TokenHandler(String rootPath, ProviderRegistry providers, CodeExchange exchange,
            IdentityProviderManager identities, AppJwt appJwt, boolean refreshing, boolean nonceRequired,
            Observers observers, OidcSuiteEvents events) {
        this.observers = observers;
        this.events = events;
        this.appJwt = appJwt;
        this.refreshing = refreshing;
        this.nonceRequired = nonceRequired;
        this.rootPath = rootPath;
        this.providers = providers;
        this.exchange = exchange;
        this.identities = identities;
    }

    @Override
    public void handle(RoutingContext context) {
        OidcSuiteProvider provider = ProviderSelector.providerIdIn(rootPath, context.normalizedPath())
                .flatMap(providers::find).orElse(null);
        if (provider == null) {
            Problems.send(context, 404, "Unknown provider");
            return;
        }
        JsonObject body = body(context);
        if (body == null) {
            Problems.send(context, 400, "A JSON body is required");
            return;
        }
        tokens(provider, body)
                .chain(tokens -> authenticate(context, provider, tokens, body.getString("nonce"))
                        .map(identity -> respond(context, provider, identity, tokens)))
                .subscribe().with(ignored -> {
                }, failure -> fail(context, provider, failure));
    }

    private static JsonObject body(RoutingContext context) {
        try {
            return context.body().asJsonObject();
        } catch (DecodeException e) {
            return null;
        }
    }

    private Uni<Tokens> tokens(OidcSuiteProvider provider, JsonObject body) {
        if (refreshing) {
            String refreshToken = body.getString("refresh_token");
            if (refreshToken == null) {
                return Uni.createFrom().failure(new IllegalArgumentException("Missing refresh_token"));
            }
            return exchange.refresh(provider, refreshToken).map(json -> tokensOf(json, refreshToken));
        }
        String idToken = body.getString("id_token");
        if (idToken != null) {
            return Uni.createFrom().item(new Tokens(idToken, null, null, null, true));
        }
        String code = body.getString("code");
        String verifier = body.getString("code_verifier");
        String redirectUri = body.getString("redirect_uri");
        if (code == null || verifier == null || redirectUri == null) {
            return Uni.createFrom().failure(new IllegalArgumentException("Missing id_token or code parameters"));
        }
        return exchange.exchange(provider, new CodeExchange.Request(code, verifier, redirectUri))
                .map(json -> tokensOf(json, null));
    }

    private static Tokens tokensOf(JsonObject json, String previousRefreshToken) {
        String received = json.getString("id_token");
        if (received == null) {
            throw new ExchangeFailedException("The provider returned no ID token");
        }
        return new Tokens(received, json.getString("access_token"), json.getLong("expires_in"),
                json.getString("refresh_token", previousRefreshToken), false);
    }

    private Uni<SecurityIdentity> authenticate(RoutingContext context, OidcSuiteProvider provider, Tokens tokens,
            String nonce) {
        TokenAuthenticationRequest request = new TokenAuthenticationRequest(new AccessTokenCredential(tokens.idToken()));
        HttpSecurityUtils.setRoutingContextAttribute(request, context);
        return identities.authenticate(request).invoke(identity -> {
            requireAudience(provider, identity);
            requireNonce(identity, nonce, nonceRequired && tokens.submitted());
        });
    }

    /**
     * A client that sent a {@code nonce} must get back an ID token that carries it, which ties the token to the
     * login that began on that client. With {@code require-nonce}, a bare ID token without one is refused.
     */
    private static void requireNonce(SecurityIdentity identity, String expected, boolean required) {
        if (expected == null && !required) {
            return;
        }
        Object actual = identity.getPrincipal() instanceof JsonWebToken token ? token.getClaim("nonce") : null;
        if (expected == null || actual == null || !MessageDigest.isEqual(expected.getBytes(UTF_8),
                actual.toString().getBytes(UTF_8))) {
            throw new AuthenticationFailedException("The ID token does not carry the expected nonce");
        }
    }

    private static void requireAudience(OidcSuiteProvider provider, SecurityIdentity identity) {
        String clientId = provider.config().clientId().orElseThrow();
        boolean addressedToUs = identity.getPrincipal() instanceof JsonWebToken token
                && token.getAudience() != null && token.getAudience().contains(clientId);
        if (!addressedToUs) {
            throw new AuthenticationFailedException("The ID token was issued for another client");
        }
    }

    private Void respond(RoutingContext context, OidcSuiteProvider provider, SecurityIdentity identity,
            Tokens tokens) {
        OidcSuiteUser user = OidcSuiteUser.from(identity).orElseThrow();
        observers.tokenRequest(provider.id(), "success");
        events.publish(refreshing ? new TokensRefreshed(provider.id()) : new LoginSucceeded(user));
        JsonObject response = new JsonObject().put("user", UserJson.of(user));
        if (appJwt.enabled()) {
            response.put("access_token", appJwt.issue(user)).put("token_type", "Bearer")
                    .put("expires_in", appJwt.lifespanSeconds());
            if (tokens.refreshToken() != null) {
                response.put("refresh_token", tokens.refreshToken());
            }
        } else {
            response.put("id_token", tokens.idToken());
            if (tokens.refreshToken() != null) {
                response.put("refresh_token", tokens.refreshToken());
            }
            if (tokens.accessToken() != null) {
                response.put("access_token", tokens.accessToken());
            }
            if (tokens.expiresIn() != null) {
                response.put("expires_in", tokens.expiresIn());
            }
        }
        context.response().putHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                .putHeader(HttpHeaders.CACHE_CONTROL, "no-store").end(response.encode());
        return null;
    }

    private void fail(RoutingContext context, OidcSuiteProvider provider, Throwable failure) {
        if (failure instanceof IllegalArgumentException) {
            Problems.send(context, 400, "Missing id_token, code or refresh_token parameters");
        } else if (failure instanceof ExchangeFailedException exchange && exchange.unavailable()) {
            observers.tokenRequest(provider.id(), "unavailable");
            Problems.send(context, 502, "The identity provider is unavailable");
        } else if (failure instanceof AuthenticationFailedException || failure instanceof ExchangeFailedException) {
            observers.tokenRequest(provider.id(), "rejected");
            Problems.send(context, 401, "Sign-in failed");
        } else {
            context.fail(failure);
        }
    }
}
