package com.github.andreytondo.oidcsuite.core.runtime;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.smallrye.mutiny.Uni;
import io.vertx.core.json.JsonObject;

/**
 * Remembers the users built for a token, so that provider calls and resolvers run once per token rather than
 * once per request. Entries live in the {@link OidcSuiteStore} for the configured time. A store that fails
 * only costs a rebuild of the user.
 */
@ApplicationScoped
public class UserCache {

    private static final Logger LOG = Logger.getLogger(UserCache.class);

    record Key(String provider, String subject, String tokenId) {

        /** The token id is hashed, so the store never holds a value that could be replayed. */
        String storageKey() {
            return "oidc-suite:user:" + provider + ":" + sha256(subject + '\0' + tokenId);
        }
    }

    private final OidcSuiteStore store;
    private final Duration ttl;
    private final Observers observers;

    @Inject
    UserCache(OidcSuiteStore store, OidcSuiteConfig config, Observers observers) {
        this.store = store;
        this.ttl = config.userCacheTtl();
        this.observers = observers;
    }

    Uni<Optional<OidcSuiteUser>> get(Key key) {
        if (ttl.isZero()) {
            return Uni.createFrom().item(Optional.empty());
        }
        return store.get(key.storageKey())
                .map(json -> json.flatMap(UserCache::decode))
                .invoke(user -> observers.userCacheLookup(user.isPresent()))
                .onFailure().recoverWithItem(failure -> {
                    LOG.warnf(failure, "Cannot read the user cache; the user will be rebuilt");
                    observers.userCacheLookup(false);
                    return Optional.empty();
                });
    }

    Uni<Void> put(Key key, OidcSuiteUser user) {
        if (ttl.isZero()) {
            return Uni.createFrom().voidItem();
        }
        return store.put(key.storageKey(), UserJson.of(user).encode(), ttl)
                .onFailure().recoverWithUni(failure -> {
                    LOG.warnf(failure, "Cannot write the user cache");
                    return Uni.createFrom().voidItem();
                });
    }

    private static Optional<OidcSuiteUser> decode(String json) {
        try {
            return Optional.of(UserJson.from(new JsonObject(json)));
        } catch (RuntimeException e) {
            LOG.debug("Ignoring an unreadable user cache entry", e);
            return Optional.empty();
        }
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
