package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.smallrye.mutiny.Uni;
import io.vertx.core.MultiMap;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.HttpRequest;
import io.vertx.ext.web.client.WebClient;

/**
 * Trades an authorization code for tokens at the provider, so that the client secret never reaches the
 * browser.
 */
@ApplicationScoped
public class CodeExchange {

    record Request(String code, String codeVerifier, String redirectUri) {
    }

    static final class ExchangeFailedException extends RuntimeException {

        ExchangeFailedException(String message) {
            super(message);
        }
    }

    private final WebClient client;
    private final Map<String, String> tokenEndpoints = new ConcurrentHashMap<>();

    @Inject
    CodeExchange(Vertx vertx) {
        this.client = WebClient.create(vertx);
    }

    Uni<JsonObject> exchange(OidcSuiteProvider provider, Request request) {
        return tokenEndpoint(provider).chain(endpoint -> post(provider, endpoint, request));
    }

    private Uni<String> tokenEndpoint(OidcSuiteProvider provider) {
        String known = tokenEndpoints.get(provider.id());
        if (known != null) {
            return Uni.createFrom().item(known);
        }
        String discovery = authServerUrl(provider) + "/.well-known/openid-configuration";
        return Uni.createFrom().completionStage(client.getAbs(discovery).send().toCompletionStage())
                .map(response -> {
                    if (response.statusCode() != 200) {
                        throw new ExchangeFailedException("Discovery failed with status " + response.statusCode());
                    }
                    String endpoint = response.bodyAsJsonObject().getString("token_endpoint");
                    tokenEndpoints.put(provider.id(), endpoint);
                    return endpoint;
                });
    }

    private Uni<JsonObject> post(OidcSuiteProvider provider, String endpoint, Request request) {
        ProviderConfig config = provider.config();
        MultiMap form = MultiMap.caseInsensitiveMultiMap()
                .add("grant_type", "authorization_code")
                .add("code", request.code())
                .add("redirect_uri", request.redirectUri())
                .add("code_verifier", request.codeVerifier());
        HttpRequest<?> http = client.postAbs(endpoint);
        config.clientSecret().ifPresentOrElse(
                secret -> http.basicAuthentication(config.clientId().orElseThrow(), secret),
                () -> form.add("client_id", config.clientId().orElseThrow()));
        return Uni.createFrom().completionStage(http.sendForm(form).toCompletionStage()).map(response -> {
            if (response.statusCode() != 200) {
                throw new ExchangeFailedException("The provider rejected the code with status " + response.statusCode());
            }
            return response.bodyAsJsonObject();
        });
    }

    private static String authServerUrl(OidcSuiteProvider provider) {
        String url = provider.config().authServerUrl().or(provider::defaultAuthServerUrl).orElseThrow();
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
