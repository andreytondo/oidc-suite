package com.github.andreytondo.oidcsuite.core.runtime;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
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

    private record Tokens(String idToken, String accessToken, Long expiresIn) {
    }

    private final String rootPath;
    private final ProviderRegistry providers;
    private final CodeExchange exchange;
    private final IdentityProviderManager identities;
    private final AppJwt appJwt;

    TokenHandler(String rootPath, ProviderRegistry providers, CodeExchange exchange,
            IdentityProviderManager identities, AppJwt appJwt) {
        this.appJwt = appJwt;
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
            Problems.send(context, 400, "A JSON body with id_token or code is required");
            return;
        }
        tokens(provider, body)
                .chain(tokens -> authenticate(context, provider, tokens)
                        .map(identity -> respond(context, identity, tokens)))
                .subscribe().with(ignored -> {
                }, failure -> fail(context, failure));
    }

    private static JsonObject body(RoutingContext context) {
        try {
            return context.body().asJsonObject();
        } catch (DecodeException e) {
            return null;
        }
    }

    private Uni<Tokens> tokens(OidcSuiteProvider provider, JsonObject body) {
        String idToken = body.getString("id_token");
        if (idToken != null) {
            return Uni.createFrom().item(new Tokens(idToken, null, null));
        }
        String code = body.getString("code");
        String verifier = body.getString("code_verifier");
        String redirectUri = body.getString("redirect_uri");
        if (code == null || verifier == null || redirectUri == null) {
            return Uni.createFrom().failure(new IllegalArgumentException("Missing id_token or code parameters"));
        }
        return exchange.exchange(provider, new CodeExchange.Request(code, verifier, redirectUri)).map(json -> {
            String received = json.getString("id_token");
            if (received == null) {
                throw new ExchangeFailedException("The provider returned no ID token");
            }
            return new Tokens(received, json.getString("access_token"), json.getLong("expires_in"));
        });
    }

    private Uni<SecurityIdentity> authenticate(RoutingContext context, OidcSuiteProvider provider, Tokens tokens) {
        TokenAuthenticationRequest request = new TokenAuthenticationRequest(new AccessTokenCredential(tokens.idToken()));
        HttpSecurityUtils.setRoutingContextAttribute(request, context);
        return identities.authenticate(request).invoke(identity -> requireAudience(provider, identity));
    }

    private static void requireAudience(OidcSuiteProvider provider, SecurityIdentity identity) {
        String clientId = provider.config().clientId().orElseThrow();
        boolean addressedToUs = identity.getPrincipal() instanceof JsonWebToken token
                && token.getAudience() != null && token.getAudience().contains(clientId);
        if (!addressedToUs) {
            throw new AuthenticationFailedException("The ID token was issued for another client");
        }
    }

    private Void respond(RoutingContext context, SecurityIdentity identity, Tokens tokens) {
        OidcSuiteUser user = OidcSuiteUser.from(identity).orElseThrow();
        JsonObject response = new JsonObject().put("user", UserJson.of(user));
        if (appJwt.enabled()) {
            response.put("access_token", appJwt.issue(user)).put("token_type", "Bearer")
                    .put("expires_in", appJwt.lifespanSeconds());
        } else {
            response.put("id_token", tokens.idToken());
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

    private static void fail(RoutingContext context, Throwable failure) {
        if (failure instanceof IllegalArgumentException) {
            Problems.send(context, 400, "Missing id_token or code parameters");
        } else if (failure instanceof ExchangeFailedException exchange && exchange.unavailable()) {
            Problems.send(context, 502, "The identity provider is unavailable");
        } else if (failure instanceof AuthenticationFailedException || failure instanceof ExchangeFailedException) {
            Problems.send(context, 401, "Sign-in failed");
        } else {
            context.fail(failure);
        }
    }
}
