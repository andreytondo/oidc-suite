package com.github.andreytondo.oidcsuite.core.login;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;

import io.vertx.core.json.JsonObject;

/** JWTs signed with a key of its own, claiming whatever issuer and audience a test needs. */
final class ForgedToken {

    private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
    private static final String KEYS_PROPERTY = "test.forged.keys";
    /**
     * Shared through the system properties because the test class is loaded twice, and the copy that configures the
     * application must verify what the copy that makes the tokens signs.
     */
    private static final KeyPair KEYS = (KeyPair) System.getProperties().computeIfAbsent(KEYS_PROPERTY,
            key -> generate());

    private ForgedToken() {
    }

    /** The verification key of tokens made here, Base64 encoded as {@code quarkus.oidc.public-key} expects. */
    static String publicKey() {
        return Base64.getEncoder().encodeToString(KEYS.getPublic().getEncoded());
    }

    static String claiming(String issuer, String subject, String audience) {
        JsonObject header = new JsonObject().put("alg", "RS256").put("typ", "JWT");
        JsonObject payload = new JsonObject().put("iss", issuer).put("sub", subject).put("aud", audience)
                .put("iat", Instant.now().getEpochSecond()).put("exp", Instant.now().plusSeconds(300).getEpochSecond());
        String signingInput = encode(header) + "." + encode(payload);
        return signingInput + "." + BASE64.encodeToString(sign(signingInput));
    }

    private static String encode(JsonObject json) {
        return BASE64.encodeToString(json.encode().getBytes(UTF_8));
    }

    private static byte[] sign(String input) {
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(KEYS.getPrivate());
            signature.update(input.getBytes(UTF_8));
            return signature.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
