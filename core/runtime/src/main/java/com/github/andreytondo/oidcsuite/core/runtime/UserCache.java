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

import io.quarkus.runtime.LaunchMode;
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
    private final Optional<ValueCipher> cipher;

    @Inject
    UserCache(OidcSuiteStore store, OidcSuiteConfig config, Observers observers) {
        this.store = store;
        this.ttl = config.userCacheTtl();
        this.observers = observers;
        this.cipher = ValueCipher.of(config.userCacheEncryptionKeys());
        if (!ttl.isZero() && cipher.isEmpty() && !(store instanceof InMemoryStore)
                && LaunchMode.current() == LaunchMode.NORMAL) {
            LOG.warn("Cached users go to a shared store in clear text. Set "
                    + "quarkus.oidc-suite.user-cache-encryption-keys to encrypt them.");
        }
    }

    Uni<Optional<OidcSuiteUser>> get(Key key) {
        if (ttl.isZero()) {
            return Uni.createFrom().item(Optional.empty());
        }
        return store.get(key.storageKey())
                .map(json -> json.flatMap(value -> open(value, key.storageKey())).flatMap(UserCache::decode))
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
        return store.put(key.storageKey(), seal(UserJson.of(user).encode(), key.storageKey()), ttl)
                .onFailure().recoverWithUni(failure -> {
                    LOG.warnf(failure, "Cannot write the user cache");
                    return Uni.createFrom().voidItem();
                });
    }

    private String seal(String json, String entryKey) {
        return cipher.map(c -> c.encrypt(json, entryKey)).orElse(json);
    }

    /** With keys, only an entry that decrypts is used: a clear one was not written by this configuration. */
    private Optional<String> open(String value, String entryKey) {
        if (cipher.isPresent()) {
            return cipher.get().decrypt(value, entryKey);
        }
        return ValueCipher.isEncrypted(value) ? Optional.empty() : Optional.of(value);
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
