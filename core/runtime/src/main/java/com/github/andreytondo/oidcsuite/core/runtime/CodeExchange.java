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

    private record Cached(JsonObject document, Instant fetchedAt, Instant expiresAt) {
    }

    /** A forced refresh of the signing keys is refused when the keys were fetched this recently. */
    private static final Duration MIN_JWKS_REFRESH = Duration.ofSeconds(10);

    private final WebClient client;
    private final Duration timeout;
    private final int retries;
    private final Duration discoveryTtl;
    private final Clock clock;
    private final Observers observers;
    private final Map<String, Cached> discoveries = new ConcurrentHashMap<>();
    private final Map<String, Cached> keySets = new ConcurrentHashMap<>();

    @Inject
    CodeExchange(Vertx vertx, OidcSuiteConfig config, Observers observers) {
        this(WebClient.create(vertx), config.exchange().timeout(), config.exchange().retries(),
                config.exchange().discoveryTtl(), Clock.systemUTC(), observers);
    }

    CodeExchange(WebClient client, Duration timeout, int retries, Duration discoveryTtl, Clock clock) {
        this(client, timeout, retries, discoveryTtl, clock, Observers.NONE);
    }

    CodeExchange(WebClient client, Duration timeout, int retries, Duration discoveryTtl, Clock clock,
            Observers observers) {
        this.observers = observers;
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
        return tokenEndpoint(provider).chain(endpoint -> post(provider, "token", endpoint, form));
    }

    /** Trades a refresh token for new tokens. The provider decides whether it also rotates the refresh token. */
    Uni<JsonObject> refresh(OidcSuiteProvider provider, String refreshToken) {
        MultiMap form = MultiMap.caseInsensitiveMultiMap()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken);
        return tokenEndpoint(provider).chain(endpoint -> post(provider, "refresh", endpoint, form));
    }

    /** Asks the provider for its discovery document now, bypassing what is remembered; it is what a health check needs. */
    Uni<Void> probe(OidcSuiteProvider provider) {
        return timed(provider, "discovery", fetchJson(authServerUrl(provider) + "/.well-known/openid-configuration",
                "Discovery")).replaceWithVoid();
    }

    private Uni<String> tokenEndpoint(OidcSuiteProvider provider) {
        return discovery(provider, "token_endpoint").map(document -> document.getString("token_endpoint"));
    }

    /**
     * The provider's discovery document, remembered for {@code exchange.discovery-ttl}. A document that lacks
     * {@code required} is refused and not remembered.
     */
    Uni<JsonObject> discovery(OidcSuiteProvider provider, String required) {
        Cached known = discoveries.get(provider.id());
        if (known != null && known.expiresAt().isAfter(clock.instant()) && known.document().containsKey(required)) {
            return Uni.createFrom().item(known.document());
        }
        String url = authServerUrl(provider) + "/.well-known/openid-configuration";
        return timed(provider, "discovery", fetchJson(url, "Discovery")).map(document -> {
            if (document.getString(required) == null) {
                throw new ExchangeFailedException("Discovery returned no " + required);
            }
            Instant now = clock.instant();
            discoveries.put(provider.id(), new Cached(document, now, now.plus(discoveryTtl)));
            return document;
        });
    }

    /**
     * The provider's signing keys (its {@code jwks_uri}), remembered like the discovery document. With
     * {@code refresh}, they are fetched again, unless they were fetched a few seconds ago: it is what a key
     * rotation at the provider needs, and it keeps a stream of forged tokens from turning into a stream of
     * requests to the provider.
     */
    Uni<JsonObject> keys(OidcSuiteProvider provider, boolean refresh) {
        Cached known = keySets.get(provider.id());
        Instant now = clock.instant();
        boolean fresh = known != null && known.expiresAt().isAfter(now);
        boolean refreshAllowed = known == null || known.fetchedAt().plus(MIN_JWKS_REFRESH).isBefore(now);
        if (known != null && fresh && !(refresh && refreshAllowed)) {
            return Uni.createFrom().item(known.document());
        }
        return discovery(provider, "jwks_uri")
                .chain(document -> timed(provider, "keys", fetchJson(document.getString("jwks_uri"), "Keys")))
                .invoke(document -> keySets.put(provider.id(),
                        new Cached(document, clock.instant(), clock.instant().plus(discoveryTtl))));
    }

    private Uni<JsonObject> fetchJson(String url, String what) {
        return withRetries(Uni.createFrom().deferred(() -> send(client.getAbs(url).timeout(timeout.toMillis()))))
                .onFailure().transform(CodeExchange::unavailable)
                .map(response -> {
                    if (response.statusCode() != 200) {
                        throw new ExchangeFailedException(what + " failed with status " + response.statusCode());
                    }
                    return response.bodyAsJsonObject();
                });
    }

    private Uni<JsonObject> post(OidcSuiteProvider provider, String operation, String endpoint, MultiMap form) {
        ProviderConfig config = provider.config();
        HttpRequest<?> http = client.postAbs(endpoint).timeout(timeout.toMillis());
        config.clientSecret().ifPresentOrElse(
                secret -> http.basicAuthentication(config.clientId().orElseThrow(), secret),
                () -> form.add("client_id", config.clientId().orElseThrow()));
        return timed(provider, operation, Uni.createFrom().completionStage(() -> http.sendForm(form).toCompletionStage())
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
                }));
    }

    /** Reports how long a call to the provider took and whether it worked. */
    private <T> Uni<T> timed(OidcSuiteProvider provider, String operation, Uni<T> call) {
        return Uni.createFrom().deferred(() -> {
            long start = System.nanoTime();
            return call.onItemOrFailure().invoke((item, failure) -> observers.providerCall(provider.id(), operation,
                    Duration.ofNanos(System.nanoTime() - start), failure == null));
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
