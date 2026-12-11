package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.smallrye.mutiny.Uni;
import io.vertx.core.MultiMap;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.HttpRequest;
import io.vertx.ext.web.client.HttpResponse;
import io.vertx.ext.web.client.WebClient;

/**
 * Trades an authorization code for tokens at the provider, so that the client secret never reaches the
 * browser.
 * <p>
 * Every call to the provider has a timeout. Only the discovery request is repeated on failure: the code is
 * single-use, so resending it after an ambiguous failure could not help.
 */
@ApplicationScoped
public class CodeExchange {

    record Request(String code, String codeVerifier, String redirectUri) {
    }

    /** The provider refused the exchange, or could not be reached; {@code unavailable} tells which. */
    static final class ExchangeFailedException extends RuntimeException {

        private final boolean unavailable;

        ExchangeFailedException(String message) {
            this(message, false, null);
        }

        ExchangeFailedException(String message, boolean unavailable, Throwable cause) {
            super(message, cause);
            this.unavailable = unavailable;
        }

        boolean unavailable() {
            return unavailable;
        }
    }

    private record TokenEndpoint(String url, Instant expiresAt) {
    }

    private final WebClient client;
    private final Duration timeout;
    private final int retries;
    private final Duration discoveryTtl;
    private final Clock clock;
    private final Map<String, TokenEndpoint> tokenEndpoints = new ConcurrentHashMap<>();

    @Inject
    CodeExchange(Vertx vertx, OidcSuiteConfig config) {
        this(WebClient.create(vertx), config.exchange().timeout(), config.exchange().retries(),
                config.exchange().discoveryTtl(), Clock.systemUTC());
    }

    CodeExchange(WebClient client, Duration timeout, int retries, Duration discoveryTtl, Clock clock) {
        this.client = client;
        this.timeout = timeout;
        this.retries = retries;
        this.discoveryTtl = discoveryTtl;
        this.clock = clock;
    }

    @PreDestroy
    void close() {
        client.close();
    }

    Uni<JsonObject> exchange(OidcSuiteProvider provider, Request request) {
        MultiMap form = MultiMap.caseInsensitiveMultiMap()
                .add("grant_type", "authorization_code")
                .add("code", request.code())
                .add("redirect_uri", request.redirectUri())
                .add("code_verifier", request.codeVerifier());
        return tokenEndpoint(provider).chain(endpoint -> post(provider, endpoint, form));
    }

    /** Trades a refresh token for new tokens. The provider decides whether it also rotates the refresh token. */
    Uni<JsonObject> refresh(OidcSuiteProvider provider, String refreshToken) {
        MultiMap form = MultiMap.caseInsensitiveMultiMap()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken);
        return tokenEndpoint(provider).chain(endpoint -> post(provider, endpoint, form));
    }

    private Uni<String> tokenEndpoint(OidcSuiteProvider provider) {
        TokenEndpoint known = tokenEndpoints.get(provider.id());
        if (known != null && known.expiresAt().isAfter(clock.instant())) {
            return Uni.createFrom().item(known.url());
        }
        String discovery = authServerUrl(provider) + "/.well-known/openid-configuration";
        return withRetries(Uni.createFrom().deferred(() -> send(client.getAbs(discovery).timeout(timeout.toMillis()))))
                .onFailure().transform(CodeExchange::unavailable)
                .map(response -> {
                    if (response.statusCode() != 200) {
                        throw new ExchangeFailedException("Discovery failed with status " + response.statusCode());
                    }
                    String url = response.bodyAsJsonObject().getString("token_endpoint");
                    if (url == null) {
                        throw new ExchangeFailedException("Discovery returned no token_endpoint");
                    }
                    tokenEndpoints.put(provider.id(), new TokenEndpoint(url, clock.instant().plus(discoveryTtl)));
                    return url;
                });
    }

    private Uni<JsonObject> post(OidcSuiteProvider provider, String endpoint, MultiMap form) {
        ProviderConfig config = provider.config();
        HttpRequest<?> http = client.postAbs(endpoint).timeout(timeout.toMillis());
        config.clientSecret().ifPresentOrElse(
                secret -> http.basicAuthentication(config.clientId().orElseThrow(), secret),
                () -> form.add("client_id", config.clientId().orElseThrow()));
        return Uni.createFrom().completionStage(() -> http.sendForm(form).toCompletionStage())
                .onFailure().transform(CodeExchange::unavailable)
                .map(response -> {
                    if (response.statusCode() >= 500) {
                        throw new ExchangeFailedException("The provider failed with status " + response.statusCode(),
                                true, null);
                    }
                    if (response.statusCode() != 200) {
                        throw new ExchangeFailedException(
                                "The provider rejected the request with status " + response.statusCode());
                    }
                    return response.bodyAsJsonObject();
                });
    }

    private static Uni<HttpResponse<Buffer>> send(
            HttpRequest<Buffer> request) {
        return Uni.createFrom().completionStage(() -> request.send().toCompletionStage())
                .invoke(response -> {
                    if (response.statusCode() >= 500) {
                        throw new DiscoveryRetry("Discovery failed with status " + response.statusCode());
                    }
                });
    }

    private <T> Uni<T> withRetries(Uni<T> call) {
        return retries > 0 ? call.onFailure(DiscoveryRetry::applies).retry().atMost(retries) : call;
    }

    private static Throwable unavailable(Throwable failure) {
        if (failure instanceof ExchangeFailedException) {
            return failure;
        }
        return new ExchangeFailedException("The provider could not be reached", true, failure);
    }

    private static String authServerUrl(OidcSuiteProvider provider) {
        String url = provider.config().authServerUrl().or(provider::defaultAuthServerUrl).orElseThrow();
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /** A discovery failure worth trying again: the provider was unreachable or answered with a server error. */
    private static final class DiscoveryRetry extends RuntimeException {

        DiscoveryRetry(String message) {
            super(message);
        }

        static boolean applies(Throwable failure) {
            return !(failure instanceof ExchangeFailedException);
        }
    }
}
