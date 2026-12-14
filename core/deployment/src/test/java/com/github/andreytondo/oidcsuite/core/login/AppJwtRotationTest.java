package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.smallrye.jwt.build.Jwt;
import io.vertx.core.json.JsonObject;

/** The signing key was replaced, and the previous one stays valid for the tokens it already signed. */
class AppJwtRotationTest {

    private static final Path DIR = tempDir();
    // The class is loaded by JUnit and again by Quarkus, so the keys are shared through system properties.
    private static final KeyPair OLD = keyPair("old");
    private static final KeyPair CURRENT = keyPair("current");
    private static final KeyPair UNKNOWN = keyPair("unknown");

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class,
                    HighPriorityResolver.class))
            .overrideConfigKey("quarkus.oidc-suite.credential.mode", "app-jwt")
            .overrideConfigKey("quarkus.oidc-suite.credential.app-jwt.sign-key-location",
                    write("current.pem", "PRIVATE KEY", CURRENT.getPrivate().getEncoded()))
            .overrideConfigKey("quarkus.oidc-suite.credential.app-jwt.verification-key-locations",
                    write("old.pem", "PUBLIC KEY", OLD.getPublic().getEncoded()))
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void newTokensAreSignedWithTheCurrentKey() {
        String token = spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
        String kid = new JsonObject(new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]))).getString("kid");

        assertEquals(keyId(CURRENT), kid);
        assertEquals(200, spa.getWithBearer("/protected", token).statusCode());
    }

    @Test
    void tokensOfThePreviousKeyAreStillAccepted() {
        assertEquals(200, spa.getWithBearer("/protected", signedWith(OLD)).statusCode());
    }

    @Test
    void tokensOfAnUnlistedKeyAreRejected() {
        assertEquals(401, spa.getWithBearer("/protected", signedWith(UNKNOWN)).statusCode());
    }

    @Test
    void aTokenCannotClaimAnotherKeyIdToBeVerifiedWithIt() {
        String claimsOld = Jwt.claims().issuer("oidc-suite").subject(TestIdp.MARIA.subject()).groups("member")
                .claim("provider", "mock").expiresIn(300).jws().keyId(keyId(OLD)).sign(UNKNOWN.getPrivate());

        assertEquals(401, spa.getWithBearer("/protected", claimsOld).statusCode());
    }

    @Test
    void bothKeysArePublished() {
        var keys = new JsonObject(spa.get("/auth/.well-known/jwks.json").body()).getJsonArray("keys");

        assertEquals(2, keys.size());
        assertEquals(keyId(CURRENT), keys.getJsonObject(0).getString("kid"));
        assertEquals(keyId(OLD), keys.getJsonObject(1).getString("kid"));
    }

    private static String signedWith(KeyPair keys) {
        return Jwt.claims().issuer("oidc-suite").subject(TestIdp.MARIA.subject()).groups("member")
                .claim("provider", "mock").expiresIn(300).jws().keyId(keyId(keys)).sign(keys.getPrivate());
    }

    /** The RFC 7638 thumbprint, computed independently of the code under test. */
    private static String keyId(KeyPair keys) {
        RSAPublicKey key = (RSAPublicKey) keys.getPublic();
        Base64.Encoder url = Base64.getUrlEncoder().withoutPadding();
        String canonical = "{\"e\":\"" + url.encodeToString(unsigned(key.getPublicExponent().toByteArray()))
                + "\",\"kty\":\"RSA\",\"n\":\"" + url.encodeToString(unsigned(key.getModulus().toByteArray())) + "\"}";
        try {
            return url.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(canonical.getBytes()));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] unsigned(byte[] bytes) {
        return bytes.length > 1 && bytes[0] == 0 ? java.util.Arrays.copyOfRange(bytes, 1, bytes.length) : bytes;
    }

    private static String write(String name, String type, byte[] der) {
        String pem = "-----BEGIN " + type + "-----\n" + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der)
                + "\n-----END " + type + "-----\n";
        try {
            return Files.writeString(DIR.resolve(name), pem).toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static synchronized Path tempDir() {
        try {
            if (System.getProperty("test.rotation.dir") == null) {
                System.setProperty("test.rotation.dir", Files.createTempDirectory("oidc-suite-keys").toString());
            }
            return Path.of(System.getProperty("test.rotation.dir"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static synchronized KeyPair keyPair(String name) {
        String property = "test.rotation." + name;
        try {
            KeyFactory factory = KeyFactory.getInstance("RSA");
            if (System.getProperty(property + ".private") == null) {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
                KeyPair generated = generator.generateKeyPair();
                System.setProperty(property + ".private",
                        Base64.getEncoder().encodeToString(generated.getPrivate().getEncoded()));
                System.setProperty(property + ".public",
                        Base64.getEncoder().encodeToString(generated.getPublic().getEncoded()));
            }
            return new KeyPair(
                    factory.generatePublic(new X509EncodedKeySpec(
                            Base64.getDecoder().decode(System.getProperty(property + ".public")))),
                    factory.generatePrivate(new PKCS8EncodedKeySpec(
                            Base64.getDecoder().decode(System.getProperty(property + ".private")))));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
