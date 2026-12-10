package com.github.andreytondo.oidcsuite.mock;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

/** Verifies RS256 JWTs against a JWKS, the way a relying party would. */
final class Jwts {

    private Jwts() {
    }

    static JsonObject verify(String jwt, JsonObject jwks) throws GeneralSecurityException {
        String[] parts = jwt.split("\\.");
        JsonObject header = json(parts[0]);
        JsonObject jwk = keyFor(header.getString("kid"), jwks.getJsonArray("keys"));

        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initVerify(KeyFactory.getInstance("RSA").generatePublic(
                new RSAPublicKeySpec(integer(jwk.getString("n")), integer(jwk.getString("e")))));
        signature.update((parts[0] + "." + parts[1]).getBytes(US_ASCII));
        assertTrue(signature.verify(Base64.getUrlDecoder().decode(parts[2])), "JWT signature must verify");
        return json(parts[1]);
    }

    private static JsonObject keyFor(String keyId, JsonArray keys) {
        return keys.stream()
                .map(JsonObject.class::cast)
                .filter(key -> keyId.equals(key.getString("kid")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No JWK with kid " + keyId));
    }

    private static BigInteger integer(String base64Url) {
        return new BigInteger(1, Base64.getUrlDecoder().decode(base64Url));
    }

    private static JsonObject json(String base64Url) {
        return new JsonObject(new String(Base64.getUrlDecoder().decode(base64Url), UTF_8));
    }
}
