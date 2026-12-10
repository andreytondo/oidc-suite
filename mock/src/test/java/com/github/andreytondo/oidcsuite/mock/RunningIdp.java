package com.github.andreytondo.oidcsuite.mock;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.vertx.core.Future;
import io.vertx.core.Vertx;

/** A {@link MockIdp} started on its own Vert.x instance for the duration of a test class. */
final class RunningIdp implements AutoCloseable {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final Vertx vertx = Vertx.vertx();
    private final MockIdp idp;
    private final MockIdpConfig config;

    private RunningIdp(MockIdpConfig config) {
        this.config = config;
        this.idp = await(MockIdp.start(vertx, config));
    }

    static RunningIdp start(MockProfile profile) {
        return start(MockIdpConfig.defaults(profile));
    }

    static RunningIdp start(MockIdpConfig config) {
        return new RunningIdp(config);
    }

    MockIdp idp() {
        return idp;
    }

    MockIdpConfig config() {
        return config;
    }

    @Override
    public void close() {
        await(idp.stop());
        await(vertx.close());
    }

    private static <T> T await(Future<T> future) {
        try {
            return future.toCompletionStage().toCompletableFuture().get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException(e);
        }
    }
}
