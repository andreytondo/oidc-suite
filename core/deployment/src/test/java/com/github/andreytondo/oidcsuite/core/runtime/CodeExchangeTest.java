package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;
import com.github.andreytondo.oidcsuite.core.TestProviderConfig;
import com.github.andreytondo.oidcsuite.core.runtime.CodeExchange.ExchangeFailedException;

import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.WebClient;

class CodeExchangeTest {

    private static final CodeExchange.Request REQUEST = new CodeExchange.Request("code", "verifier", "https://app/cb");

    private final Vertx vertx = Vertx.vertx();
    private final AtomicInteger discoveries = new AtomicInteger();
    private final AtomicInteger tokenCalls = new AtomicInteger();
    private final MutableClock clock = new MutableClock();
    private volatile Consumer<HttpServerRequest> discovery;
    private volatile Consumer<HttpServerRequest> token;
    private HttpServer server;
    private OidcSuiteProvider provider;

    @BeforeEach
    void startProvider() throws Exception {
        discovery = request -> request.response().end(new JsonObject().put("token_endpoint", endpoint()).encode());
        token = request -> request.response().end(new JsonObject().put("id_token", "jwt").encode());
        server = vertx.createHttpServer().requestHandler(request -> {
            if (request.path().endsWith("/.well-known/openid-configuration")) {
                discoveries.incrementAndGet();
                discovery.accept(request);
            } else {
                tokenCalls.incrementAndGet();
                token.accept(request);
            }
        }).listen(0).toCompletionStage().toCompletableFuture().get(5, TimeUnit.SECONDS);
        provider = new StubProvider(TestProviderConfig.complete("http://localhost:" + server.actualPort()));
    }

    @AfterEach
    void stopProvider() throws Exception {
        server.close().toCompletionStage().toCompletableFuture().get(5, TimeUnit.SECONDS);
        vertx.close().toCompletionStage().toCompletableFuture().get(5, TimeUnit.SECONDS);
    }

    @Test
    void exchangesTheCode() {
        assertEquals("jwt", exchange(1, Duration.ofHours(1)).getString("id_token"));
    }

    @Test
    void givesUpOnAProviderThatDoesNotAnswerInTime() {
        discovery = request -> {
        };

        ExchangeFailedException failure = assertThrows(ExchangeFailedException.class,
                () -> exchange(0, Duration.ofHours(1), Duration.ofMillis(200)));

        assertTrue(failure.unavailable());
    }

    @Test
    void repeatsDiscoveryAfterAServerError() {
        discovery = request -> {
            if (discoveries.get() == 1) {
                request.response().setStatusCode(503).end();
            } else {
                request.response().end(new JsonObject().put("token_endpoint", endpoint()).encode());
            }
        };

        assertEquals("jwt", exchange(1, Duration.ofHours(1)).getString("id_token"));
        assertEquals(2, discoveries.get());
    }

    @Test
    void stopsRepeatingDiscoveryAfterTheConfiguredRetries() {
        discovery = request -> request.response().setStatusCode(503).end();

        ExchangeFailedException failure = assertThrows(ExchangeFailedException.class,
                () -> exchange(1, Duration.ofHours(1)));

        assertTrue(failure.unavailable());
        assertEquals(2, discoveries.get());
    }

    @Test
    void neverResendsTheCode() {
        token = request -> request.response().setStatusCode(503).end();

        ExchangeFailedException failure = assertThrows(ExchangeFailedException.class,
                () -> exchange(3, Duration.ofHours(1)));

        assertTrue(failure.unavailable());
        assertEquals(1, tokenCalls.get());
    }

    @Test
    void aRejectedCodeIsNotAnOutage() {
        token = request -> request.response().setStatusCode(400).end();

        ExchangeFailedException failure = assertThrows(ExchangeFailedException.class,
                () -> exchange(1, Duration.ofHours(1)));

        assertFalse(failure.unavailable());
    }

    @Test
    void remembersTheTokenEndpointUntilItExpires() {
        CodeExchange exchange = exchanger(1, Duration.ofMinutes(10), Duration.ofSeconds(5));

        run(exchange);
        run(exchange);
        assertEquals(1, discoveries.get());

        clock.advance(Duration.ofMinutes(11));
        run(exchange);
        assertEquals(2, discoveries.get());
    }

    @Test
    void refusesADiscoveryDocumentWithoutTokenEndpoint() {
        discovery = request -> request.response().end("{}");

        assertThrows(ExchangeFailedException.class, () -> exchange(1, Duration.ofHours(1)));
    }

    private JsonObject exchange(int retries, Duration ttl) {
        return exchange(retries, ttl, Duration.ofSeconds(5));
    }

    private JsonObject exchange(int retries, Duration ttl, Duration timeout) {
        return run(exchanger(retries, ttl, timeout));
    }

    private CodeExchange exchanger(int retries, Duration ttl, Duration timeout) {
        return new CodeExchange(WebClient.create(vertx), timeout, retries, ttl, clock);
    }

    private JsonObject run(CodeExchange exchange) {
        try {
            return exchange.exchange(provider, REQUEST).await().atMost(Duration.ofSeconds(10));
        } catch (RuntimeException e) {
            throw e.getCause() instanceof ExchangeFailedException failure ? failure : e;
        }
    }

    private String endpoint() {
        return "http://localhost:" + server.actualPort() + "/token";
    }

    private record StubProvider(ProviderConfig config) implements OidcSuiteProvider {

        @Override
        public String id() {
            return "stub";
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2030-01-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
