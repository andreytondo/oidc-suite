package com.github.andreytondo.oidcsuite.core.runtime;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.logging.Logger;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig.Credential.Mode;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;

import io.quarkus.oidc.OidcTenantConfig;
import io.quarkus.oidc.runtime.OidcTenantConfig.ApplicationType;
import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.configuration.ConfigurationException;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.jwt.build.Jwt;
import io.smallrye.jwt.build.JwtClaimsBuilder;
import io.smallrye.jwt.util.KeyUtils;
import io.vertx.core.json.JsonObject;

/**
 * The application's own credential: a JWT that carries the {@link OidcSuiteUser}, so that resolvers run once
 * when the token is issued and not on every request.
 */
@ApplicationScoped
public class AppJwt {

    static final String TENANT_ID = "oidc-suite-app";

    private static final Logger LOG = Logger.getLogger(AppJwt.class);
    private static final String PROVIDER = "provider";
    private static final String ATTRIBUTES = "attributes";

    private final OidcSuiteConfig.AppJwt config;
    private final boolean enabled;
    private final PrivateKey signingKey;
    private final PublicKey verificationKey;

    @Inject
    AppJwt(OidcSuiteConfig config) {
        this.config = config.credential().appJwt();
        this.enabled = config.credential().mode() == Mode.APP_JWT;
        if (enabled) {
            KeyPair keys = loadKeys(this.config);
            this.signingKey = keys.getPrivate();
            this.verificationKey = keys.getPublic();
        } else {
            this.signingKey = null;
            this.verificationKey = null;
        }
    }

    boolean enabled() {
        return enabled;
    }

    boolean issuedBy(String issuer) {
        return enabled && config.issuer().equals(issuer);
    }

    long lifespanSeconds() {
        return config.lifespan().toSeconds();
    }

    String issue(OidcSuiteUser user) {
        JwtClaimsBuilder claims = Jwt.claims()
                .issuer(config.issuer())
                .subject(user.subject())
                .groups(user.roles())
                .claim(PROVIDER, user.provider())
                .claim("email_verified", user.emailVerified())
                .claim(ATTRIBUTES, user.attributes())
                .issuedAt(Instant.now())
                .expiresIn(config.lifespan());
        optionalClaim(claims, "name", user.name());
        optionalClaim(claims, "email", user.email());
        optionalClaim(claims, "picture", user.picture());
        return claims.jws().sign(signingKey);
    }

    private static void optionalClaim(JwtClaimsBuilder claims, String name, String value) {
        if (value != null) {
            claims.claim(name, value);
        }
    }

    OidcTenantConfig tenant() {
        return OidcTenantConfig.builder()
                .tenantId(TENANT_ID)
                .applicationType(ApplicationType.SERVICE)
                .publicKey(Base64.getEncoder().encodeToString(verificationKey.getEncoded()))
                .token().issuer(config.issuer()).end()
                .build();
    }

    OidcSuiteUser toUser(SecurityIdentity identity) {
        JsonWebToken token = (JsonWebToken) identity.getPrincipal();
        Object attributes = token.getClaim(ATTRIBUTES);
        return new OidcSuiteUser(token.getClaim(PROVIDER), token.getSubject(), token.getClaim("name"),
                token.getClaim("email"), Boolean.TRUE.equals(token.getClaim("email_verified")),
                token.getClaim("picture"), identity.getRoles(),
                attributes == null ? Map.of() : new JsonObject(attributes.toString()).getMap());
    }

    /**
     * A key generated at startup invalidates every token on restart and is not shared between instances, so
     * outside development and tests the application must be told which key to use.
     */
    static void requireKeyInProduction(LaunchMode mode, Optional<String> signKeyLocation) {
        if (mode == LaunchMode.NORMAL && signKeyLocation.isEmpty()) {
            throw new ConfigurationException(
                    "quarkus.oidc-suite.credential.app-jwt.sign-key-location is required when credential.mode is "
                            + "app-jwt, because a generated key would not survive a restart or be shared between instances");
        }
    }

    private static KeyPair loadKeys(OidcSuiteConfig.AppJwt config) {
        try {
            if (config.signKeyLocation().isEmpty()) {
                requireKeyInProduction(LaunchMode.current(), config.signKeyLocation());
                LOG.warn("No quarkus.oidc-suite.credential.app-jwt.sign-key-location: using a key generated at "
                        + "startup, so issued tokens stop working on restart and across instances");
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
                return generator.generateKeyPair();
            }
            PrivateKey signing = KeyUtils.readPrivateKey(config.signKeyLocation().get());
            if (!(signing instanceof RSAPrivateCrtKey rsa)) {
                throw new IllegalStateException("The app-jwt sign key must be an RSA private key");
            }
            PublicKey verification = KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(rsa.getModulus(), rsa.getPublicExponent()));
            return new KeyPair(verification, signing);
        } catch (GeneralSecurityException | IOException e) {
            throw new IllegalStateException("Cannot load the app-jwt keys", e);
        }
    }
}
