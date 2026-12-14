package com.github.andreytondo.oidcsuite.redis;

import java.time.Duration;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.quarkus.redis.datasource.ReactiveRedisDataSource;
import io.quarkus.redis.datasource.keys.ReactiveKeyCommands;
import io.quarkus.redis.datasource.value.ReactiveValueCommands;
import io.smallrye.mutiny.Uni;

/**
 * The suite's shared state in Redis, through the default {@code quarkus-redis-client}. Declaring it replaces
 * the in-memory store, so adding this extension and {@code quarkus.redis.hosts} is all it takes.
 * <p>
 * Expiry is left to Redis. A counter that lost its expiry (the instance died between {@code INCR} and
 * {@code PEXPIRE}) gets one on its next use, so a client is never counted forever.
 */
@ApplicationScoped
public class RedisStore implements OidcSuiteStore {

    private final ReactiveValueCommands<String, String> values;
    private final ReactiveKeyCommands<String> keys;

    @Inject
    RedisStore(ReactiveRedisDataSource redis) {
        this.values = redis.value(String.class);
        this.keys = redis.key();
    }

    @Override
    public Uni<Optional<String>> get(String key) {
        return values.get(key).map(Optional::ofNullable);
    }

    @Override
    public Uni<Void> put(String key, String value, Duration ttl) {
        return values.psetex(key, Math.max(1, ttl.toMillis()), value);
    }

    @Override
    public Uni<Void> remove(String key) {
        return keys.del(key).replaceWithVoid();
    }

    @Override
    public Uni<Counter> increment(String key, Duration ttl) {
        return values.incr(key).chain(count -> keys.pttl(key)
                .chain(millis -> millis >= 0 ? Uni.createFrom().item(millis)
                        : keys.pexpire(key, ttl).replaceWith(ttl.toMillis()))
                .map(millis -> new Counter(count, Duration.ofMillis(millis))));
    }
}
