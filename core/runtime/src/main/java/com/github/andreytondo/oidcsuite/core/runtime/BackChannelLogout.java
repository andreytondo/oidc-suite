package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;
import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jwa.AlgorithmConstraints.ConstraintType;
import org.jose4j.jwk.JsonWebKey;
import org.jose4j.jwk.JsonWebKeySet;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.consumer.InvalidJwtException;
import org.jose4j.jwt.consumer.JwtConsumer;
import org.jose4j.jwt.consumer.JwtConsumerBuilder;
import org.jose4j.keys.resolvers.JwksVerificationKeyResolver;
import org.jose4j.lang.JoseException;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.event.LoggedOut;
import com.github.andreytondo.oidcsuite.core.runtime.CodeExchange.ExchangeFailedException;
import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.smallrye.mutiny.Uni;
import io.vertx.core.json.JsonObject;

/**
 * Takes the <a href="https://openid.net/specs/openid-connect-backchannel-1_0.html">back-channel logout</a>
 * request of a provider: it verifies the {@code logout_token} against the provider's keys and revokes the
 * application tokens ({@code app-jwt}) of the user it names, on the spot.
 * <p>
 * Each logout token is accepted once. It is recorded before the revocation and forgotten if the revocation
 * fails, so the provider's retry is not mistaken for a replay.
 */
@ApplicationScoped
public class BackChannelLogout {

    private static final Logger LOG = Logger.getLogger(BackChannelLogout.class);
    private static final String EVENT = "http://schemas.openid.net/event/backchannel-logout";
    private static final Duration REPLAY_WINDOW = Duration.ofMinutes(10);
    private static final AlgorithmConstraints SIGNATURES = new AlgorithmConstraints(ConstraintType.PERMIT,
            AlgorithmIdentifiers.RSA_USING_SHA256, AlgorithmIdentifiers.RSA_USING_SHA384,
            AlgorithmIdentifiers.RSA_USING_SHA512, AlgorithmIdentifiers.RSA_PSS_USING_SHA256,
            AlgorithmIdentifiers.ECDSA_USING_P256_CURVE_AND_SHA256, AlgorithmIdentifiers.ECDSA_USING_P384_CURVE_AND_SHA384);

    /** The provider sent a logout token that is not valid; it is the provider's mistake, not an outage. */
    static class InvalidLogoutTokenException extends RuntimeException {

        InvalidLogoutTokenException(String message) {
            super(message);
        }
    }

    private final CodeExchange exchange;
    private final TokenRevocations revocations;
    private final OidcSuiteStore store;
    private final OidcSuiteEvents events;

    @Inject
    BackChannelLogout(CodeExchange exchange, TokenRevocations revocations, OidcSuiteStore store,
            OidcSuiteEvents events) {
        this.exchange = exchange;
        this.revocations = revocations;
        this.store = store;
        this.events = events;
    }

    /** Fails with {@link InvalidLogoutTokenException} for a token to refuse, and with anything else for an outage. */
    Uni<Void> handle(OidcSuiteProvider provider, String logoutToken) {
        return verify(provider, logoutToken, false)
                .onFailure(InvalidSignature.class).recoverWithUni(() -> verify(provider, logoutToken, true))
                .onFailure(InvalidSignature.class).transform(failure -> new InvalidLogoutTokenException(failure.getMessage()))
                .chain(claims -> revoke(provider, claims));
    }

    private Uni<JwtClaims> verify(OidcSuiteProvider provider, String logoutToken, boolean refreshKeys) {
        return exchange.keys(provider, refreshKeys).map(keys -> {
            JwtClaims claims = consume(provider, logoutToken, keys);
            check(provider, claims);
            return claims;
        });
    }

    private static JwtClaims consume(OidcSuiteProvider provider, String logoutToken, JsonObject keys) {
        List<JsonWebKey> jwks;
        try {
            jwks = new JsonWebKeySet(keys.encode()).getJsonWebKeys();
        } catch (JoseException e) {
            throw new ExchangeFailedException("The provider published unreadable keys", true, e);
        }
        JwtConsumer consumer = new JwtConsumerBuilder()
                .setVerificationKeyResolver(new JwksVerificationKeyResolver(jwks))
                .setJwsAlgorithmConstraints(SIGNATURES)
                .setExpectedAudience(provider.config().clientId().orElseThrow())
                .setRequireIssuedAt()
                .setRequireJwtId()
                .build();
        try {
            return consumer.processToClaims(logoutToken);
        } catch (InvalidJwtException e) {
            throw e.hasErrorCode(org.jose4j.jwt.consumer.ErrorCodes.SIGNATURE_INVALID)
                    || e.hasErrorCode(org.jose4j.jwt.consumer.ErrorCodes.SIGNATURE_MISSING)
                            ? new InvalidSignature(e.getMessage())
                            : new InvalidLogoutTokenException(e.getMessage());
        }
    }

    private static void check(OidcSuiteProvider provider, JwtClaims claims) {
        try {
            if (!provider.acceptsIssuer(claims.getIssuer())) {
                throw new InvalidLogoutTokenException("The logout token was not issued by this provider");
            }
            if (!(claims.getClaimValue("events") instanceof Map<?, ?> events) || !events.containsKey(EVENT)) {
                throw new InvalidLogoutTokenException("Not a back-channel logout event");
            }
            if (claims.hasClaim("nonce")) {
                throw new InvalidLogoutTokenException("A logout token must not carry a nonce");
            }
            if (claims.getSubject() == null) {
                throw new InvalidLogoutTokenException("The logout token names no subject");
            }
        } catch (org.jose4j.jwt.MalformedClaimException e) {
            throw new InvalidLogoutTokenException(e.getMessage());
        }
    }

    private Uni<Void> revoke(OidcSuiteProvider provider, JwtClaims claims) {
        String subject;
        String key;
        try {
            subject = claims.getSubject();
            key = "oidc-suite:logout-token:" + provider.id() + ":" + UserCache.sha256(claims.getJwtId());
        } catch (org.jose4j.jwt.MalformedClaimException e) {
            throw new InvalidLogoutTokenException(e.getMessage());
        }
        return store.increment(key, REPLAY_WINDOW).chain(seen -> {
            if (seen.count() > 1) {
                return Uni.createFrom().<Void> failure(new InvalidLogoutTokenException("The logout token was already used"));
            }
            return revocations.revokeAll(provider.id(), subject)
                    .onFailure().call(failure -> store.remove(key).onFailure().recoverWithNull());
        }).invoke(() -> {
            LOG.debugf("Back-channel logout of %s at %s", subject, provider.id());
            events.publish(new LoggedOut(provider.id()));
        });
    }

    /** The signature did not check out, which may only mean the provider rotated its keys. */
    private static final class InvalidSignature extends InvalidLogoutTokenException {

        InvalidSignature(String message) {
            super(message);
        }
    }
}
