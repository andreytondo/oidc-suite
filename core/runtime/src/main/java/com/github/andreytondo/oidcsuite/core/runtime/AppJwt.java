package com.github.andreytondo.oidcsuite.core.runtime;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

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
import io.vertx.core.json.JsonArray;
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
    private final String currentKeyId;
    private final Map<String, RSAPublicKey> verificationKeys = new LinkedHashMap<>();
    private final Map<String, OidcTenantConfig> tenants = new LinkedHashMap<>();

    @Inject
    AppJwt(OidcSuiteConfig config) {
        this.config = config.credential().appJwt();
        this.enabled = config.credential().mode() == Mode.APP_JWT;
        if (enabled) {
            KeyPair keys = loadKeys(this.config);
            this.signingKey = keys.getPrivate();
            RSAPublicKey current = (RSAPublicKey) keys.getPublic();
            this.currentKeyId = keyId(current);
            verificationKeys.put(currentKeyId, current);
            for (String location : this.config.verificationKeyLocations().orElse(List.of())) {
                RSAPublicKey previous = readVerificationKey(location);
                verificationKeys.putIfAbsent(keyId(previous), previous);
            }
            verificationKeys.forEach((kid, key) -> tenants.put(kid, tenant(kid, key)));
        } else {
            this.signingKey = null;
            this.currentKeyId = null;
        }
    }

    boolean enabled() {
        return enabled;
    }

    /** Whether the tenant is one of those that verify the application's own tokens. */
    static boolean isAppTenant(String tenantId) {
        return tenantId != null && (tenantId.equals(TENANT_ID) || tenantId.startsWith(TENANT_ID + "/"));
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
                .claim("jti", UUID.randomUUID().toString())
                .claim(PROVIDER, user.provider())
                .claim("email_verified", user.emailVerified())
                .claim(ATTRIBUTES, user.attributes())
                .issuedAt(Instant.now())
                .expiresIn(config.lifespan());
        optionalClaim(claims, "name", user.name());
        optionalClaim(claims, "email", user.email());
        optionalClaim(claims, "picture", user.picture());
        return claims.jws().keyId(currentKeyId).sign(signingKey);
    }

    private static void optionalClaim(JwtClaimsBuilder claims, String name, String value) {
        if (value != null) {
            claims.claim(name, value);
        }
    }

    /** One tenant per key that may have signed a token still in circulation, by key id. */
    Map<String, OidcTenantConfig> tenants() {
        return tenants;
    }

    /** The tenant for the key named by {@code kid}; the current key's when it is absent or unknown. */
    OidcTenantConfig tenantFor(String kid) {
        return tenants.getOrDefault(kid, tenants.get(currentKeyId));
    }

    /** The public keys, in the JSON Web Key Set format, for other services to verify the tokens. */
    JsonObject jwks() {
        JsonArray keys = new JsonArray();
        verificationKeys.forEach((kid, key) -> keys.add(new JsonObject().put("kty", "RSA").put("use", "sig")
                .put("alg", "RS256").put("kid", kid).put("n", unsigned(key.getModulus()))
                .put("e", unsigned(key.getPublicExponent()))));
        return new JsonObject().put("keys", keys);
    }

    private OidcTenantConfig tenant(String kid, RSAPublicKey key) {
        return OidcTenantConfig.builder()
                .tenantId(TENANT_ID + "/" + kid)
                .applicationType(ApplicationType.SERVICE)
                .publicKey(Base64.getEncoder().encodeToString(key.getEncoded()))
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

    /** The RFC 7638 thumbprint of the key, which names it without anything to configure. */
    static String keyId(RSAPublicKey key) {
        String canonical = "{\"e\":\"" + unsigned(key.getPublicExponent()) + "\",\"kty\":\"RSA\",\"n\":\""
                + unsigned(key.getModulus()) + "\"}";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String unsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        int start = bytes.length > 1 && bytes[0] == 0 ? 1 : 0;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOfRange(bytes, start,
                bytes.length));
    }

    /** Reads the key from a file when the location names one, and otherwise from the classpath or a URL. */
    private static PrivateKey readPrivate(String location) throws GeneralSecurityException, IOException {
        Path file = Path.of(location);
        return Files.isRegularFile(file) ? KeyUtils.decodePrivateKey(Files.readString(file))
                : KeyUtils.readPrivateKey(location);
    }

    private static PublicKey readPublic(String location) throws GeneralSecurityException, IOException {
        Path file = Path.of(location);
        return Files.isRegularFile(file) ? KeyUtils.decodePublicKey(Files.readString(file))
                : KeyUtils.readPublicKey(location);
    }

    private static RSAPublicKey readVerificationKey(String location) {
        try {
            if (readPublic(location) instanceof RSAPublicKey rsa) {
                return rsa;
            }
            throw new IllegalStateException("The app-jwt verification key " + location + " must be an RSA public key");
        } catch (GeneralSecurityException | IOException e) {
            throw new IllegalStateException("Cannot load the app-jwt verification key " + location, e);
        }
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
            PrivateKey signing = readPrivate(config.signKeyLocation().get());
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
