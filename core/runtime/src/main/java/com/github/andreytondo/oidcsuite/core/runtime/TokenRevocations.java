package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.logging.Logger;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.quarkus.security.AuthenticationFailedException;
import io.smallrye.mutiny.Uni;

/**
 * Which tokens of the application ({@code app-jwt}) were revoked before they expired. A token can be revoked
 * on its own, or every token of a user issued up to a moment can. Entries only need to outlive the tokens
 * they cover, so they expire with them.
 * <p>
 * When the store cannot answer, the token is refused: accepting it could let a revoked token through.
 */
@ApplicationScoped
public class TokenRevocations {

    private static final Logger LOG = Logger.getLogger(TokenRevocations.class);

    private final OidcSuiteStore store;
    private final Duration lifespan;

    @Inject
    TokenRevocations(OidcSuiteStore store, OidcSuiteConfig config) {
        this.store = store;
        this.lifespan = config.credential().appJwt().lifespan();
    }

    /** Revokes this token only. */
    Uni<Void> revoke(JsonWebToken token) {
        String id = token.getTokenID();
        if (id == null) {
            return Uni.createFrom().voidItem();
        }
        Duration remaining = Duration.between(Instant.now(), Instant.ofEpochSecond(token.getExpirationTime()));
        if (remaining.isNegative() || remaining.isZero()) {
            return Uni.createFrom().voidItem();
        }
        return store.put(tokenKey(id), "1", remaining);
    }

    /** Revokes every token of the user issued up to now. */
    Uni<Void> revokeAll(String provider, String subject) {
        return store.put(userKey(provider, subject), String.valueOf(Instant.now().getEpochSecond()), lifespan);
    }

    /** Completes when the token is still good, and fails with {@link AuthenticationFailedException} when not. */
    Uni<Void> verify(JsonWebToken token) {
        String id = token.getTokenID();
        Uni<Optional<String>> single = id == null ? Uni.createFrom().item(Optional.empty()) : store.get(tokenKey(id));
        Uni<Optional<String>> user = store.get(userKey(token.getClaim("provider"), token.getSubject()));
        return Uni.combine().all().unis(single, user).asTuple()
                .onFailure().transform(failure -> {
                    LOG.warn("Cannot tell whether the token was revoked; refusing it", failure);
                    return new AuthenticationFailedException("Cannot verify that the token was not revoked");
                })
                .invoke(both -> {
                    if (both.getItem1().isPresent() || isBefore(token, both.getItem2())) {
                        throw new AuthenticationFailedException("The token was revoked");
                    }
                })
                .replaceWithVoid();
    }

    private static boolean isBefore(JsonWebToken token, Optional<String> revokedUpTo) {
        return revokedUpTo.isPresent() && token.getIssuedAtTime() <= Long.parseLong(revokedUpTo.get());
    }

    private static String tokenKey(String id) {
        return "oidc-suite:revoked:" + id;
    }

    private static String userKey(String provider, String subject) {
        return "oidc-suite:revoked-before:" + provider + ":" + UserCache.sha256(subject);
    }
}
