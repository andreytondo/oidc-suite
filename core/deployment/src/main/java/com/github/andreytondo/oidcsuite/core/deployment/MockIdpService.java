package com.github.andreytondo.oidcsuite.core.deployment;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.github.andreytondo.oidcsuite.mock.MockIdp;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;

import io.quarkus.deployment.builditem.Startable;
import io.vertx.core.Vertx;

/** An in-process fake identity provider, run as a dev service. */
final class MockIdpService implements Startable {

    private static final long TIMEOUT_SECONDS = 10;

    private final ConfiguredProviders.Provider provider;
    private final MockIdpConfig config;
    private Vertx vertx;
    private MockIdp idp;

    MockIdpService(ConfiguredProviders.Provider provider, Duration tokenLifetime) {
        this.provider = provider;
        this.config = MockIdpConfig.defaults(provider.profile()).withTokenLifetime(tokenLifetime);
    }

    @Override
    public void start() {
        vertx = Vertx.vertx();
        try {
            idp = MockIdp.start(vertx, config).toCompletionStage().toCompletableFuture()
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while starting the mock identity provider", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Cannot start the mock identity provider", e);
        }
    }

    String issuer() {
        return idp.issuer();
    }

    MockIdpConfig config() {
        return config;
    }

    @Override
    public String getConnectionInfo() {
        return idp == null ? "" : idp.issuer();
    }

    @Override
    public String getContainerId() {
        return "oidc-suite-mock-" + provider.id();
    }

    @Override
    public void close() {
        if (idp == null) {
            return;
        }
        try {
            idp.stop().toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            vertx.close().toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Cannot stop the mock identity provider", e);
        } finally {
            idp = null;
        }
    }
}
