package com.github.andreytondo.oidcsuite.core.login;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigInteger;
import java.net.http.HttpResponse;
import java.security.KeyFactory;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;
import io.vertx.core.json.JsonObject;

/**
 * Well-known attacks on JWT verification, aimed at the application's own tokens and at the provider's: a token
 * that says it needs no signature, one that swaps the algorithm for a symmetric one keyed with the public key,
 * and one whose claims were edited after signing. None of them may get through.
 */
class TokenAttacksTest {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    @RegisterExtension
    @Order(1)
    static final TestIdp IDP = new TestIdp();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, TestIdp.class, Browser.class, Spa.class,
                    HighPriorityResolver.class))
            .overrideConfigKey("quarkus.oidc-suite.credential.mode", "app-jwt")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.auth-server-url", "${" + TestIdp.ISSUER_PROPERTY + "}")
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-id", TestIdp.CONFIG.clientId())
            .overrideConfigKey("quarkus.oidc-suite.providers.mock.client-secret", TestIdp.CONFIG.clientSecret());

    private final Spa spa = new Spa();

    @Test
    void theHonestTokenWorks() {
        assertEquals(200, spa.getWithBearer("/protected", validToken()).statusCode());
    }

    @Test
    void aTokenThatNeedsNoSignatureIsRefused() {
        String token = validToken();
        for (String alg : List.of("none", "None", "NONE", "nOnE")) {
            JsonObject header = header(token).put("alg", alg);
            assertEquals(401, spa.getWithBearer("/protected", join(header, payload(token), "")).statusCode(), alg);
        }
    }

    @Test
    void aTokenWithoutItsSignatureIsRefused() {
        String token = validToken();
        String[] parts = token.split("\\.");

        assertEquals(401, spa.getWithBearer("/protected", parts[0] + "." + parts[1] + ".").statusCode());
        assertEquals(401, spa.getWithBearer("/protected", parts[0] + "." + parts[1]).statusCode());
    }

    @Test
    void aSymmetricAlgorithmKeyedWithThePublicKeyIsRefused() throws Exception {
        String token = validToken();
        byte[] publicKey = publicKeyBytes();
        for (String alg : List.of("HS256", "HS384", "HS512")) {
            JsonObject header = header(token).put("alg", alg);
            String input = B64.encodeToString(header.encode().getBytes(UTF_8)) + "."
                    + B64.encodeToString(payload(token).encode().getBytes(UTF_8));
            String forged = input + "." + B64.encodeToString(hmac("HmacSHA" + alg.substring(2), publicKey, input));

            assertEquals(401, spa.getWithBearer("/protected", forged).statusCode(), alg);
        }
    }

    @Test
    void editedClaimsDoNotKeepTheOriginalSignature() {
        String token = validToken();
        JsonObject edited = payload(token).put("sub", TestIdp.JOAO.subject()).put("groups",
                new io.vertx.core.json.JsonArray().add("admin"));
        String forged = B64.encodeToString(header(token).encode().getBytes(UTF_8)) + "."
                + B64.encodeToString(edited.encode().getBytes(UTF_8)) + "." + token.split("\\.")[2];

        assertEquals(401, spa.getWithBearer("/protected", forged).statusCode());
    }

    @Test
    void aKeyIdThatIsNotOursIsRefused() {
        String token = validToken();
        for (String kid : new String[] { "unknown", "", "../../etc/passwd", "a".repeat(5000) }) {
            JsonObject header = header(token).put("kid", kid);
            String forged = join(header, payload(token), token.split("\\.")[2]);

            assertEquals(401, spa.getWithBearer("/protected", forged).statusCode(), "kid=" + kid.length());
        }
        JsonObject header = header(token);
        header.remove("kid");
        assertEquals(401,
                spa.getWithBearer("/protected", join(header, payload(token), token.split("\\.")[2])).statusCode());
    }

    @Test
    void anIdTokenThatNeedsNoSignatureCannotBeExchanged() {
        String idToken = IDP.idToken(TestIdp.MARIA, TestIdp.issuer());
        JsonObject header = header(idToken).put("alg", "none");

        HttpResponse<String> response = spa.postToken(
                new JsonObject().put("id_token", join(header, payload(idToken), "")).encode());

        assertEquals(401, response.statusCode());
    }

    @Test
    void anIdTokenKeyedWithTheClientSecretIsRefused() throws Exception {
        String idToken = IDP.idToken(TestIdp.MARIA, TestIdp.issuer());
        JsonObject header = header(idToken).put("alg", "HS256");
        String input = B64.encodeToString(header.encode().getBytes(UTF_8)) + "."
                + B64.encodeToString(payload(idToken).encode().getBytes(UTF_8));
        String forged = input + "." + B64.encodeToString(
                hmac("HmacSHA256", TestIdp.CONFIG.clientSecret().getBytes(UTF_8), input));

        assertEquals(401, spa.postToken(new JsonObject().put("id_token", forged).encode()).statusCode());
    }

    @Test
    void anOversizedBodyIsRefusedBeforeItIsRead() {
        String huge = new JsonObject().put("id_token", "x".repeat(64 * 1024)).encode();

        assertEquals(413, spa.postToken(huge).statusCode());
    }

    private String validToken() {
        return spa.signIn(TestIdp.MARIA.subject()).getString("access_token");
    }

    private byte[] publicKeyBytes() throws Exception {
        JsonObject key = new JsonObject(spa.get("/auth/.well-known/jwks.json").body()).getJsonArray("keys")
                .getJsonObject(0);
        BigInteger n = new BigInteger(1, Base64.getUrlDecoder().decode(key.getString("n")));
        BigInteger e = new BigInteger(1, Base64.getUrlDecoder().decode(key.getString("e")));
        return KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(n, e)).getEncoded();
    }

    private static byte[] hmac(String algorithm, byte[] key, String input) throws Exception {
        Mac mac = Mac.getInstance(algorithm);
        mac.init(new SecretKeySpec(key, algorithm));
        return mac.doFinal(input.getBytes(UTF_8));
    }

    private static JsonObject header(String token) {
        return new JsonObject(new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), UTF_8));
    }

    private static JsonObject payload(String token) {
        return new JsonObject(new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), UTF_8));
    }

    private static String join(JsonObject header, JsonObject payload, String signature) {
        return B64.encodeToString(header.encode().getBytes(UTF_8)) + "."
                + B64.encodeToString(payload.encode().getBytes(UTF_8)) + "." + signature;
    }
}
