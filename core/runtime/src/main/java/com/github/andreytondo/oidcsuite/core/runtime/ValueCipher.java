package com.github.andreytondo.oidcsuite.core.runtime;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM for the values the suite puts in a shared store. The entry's own key is the associated data, so a
 * value copied under another key does not decrypt. The first key encrypts, any key decrypts, which allows
 * replacing a key without emptying the store.
 */
final class ValueCipher {

    private static final String PREFIX = "enc1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final List<SecretKeySpec> keys;
    private final SecureRandom random = new SecureRandom();

    ValueCipher(List<String> base64Keys) {
        List<SecretKeySpec> parsed = new ArrayList<>();
        for (String key : base64Keys) {
            byte[] bytes;
            try {
                bytes = Base64.getDecoder().decode(key.trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("quarkus.oidc-suite.user-cache-encryption-keys: a key is not Base64");
            }
            if (bytes.length != 32) {
                throw new IllegalArgumentException(
                        "quarkus.oidc-suite.user-cache-encryption-keys: each key must have 32 bytes, this one has "
                                + bytes.length);
            }
            parsed.add(new SecretKeySpec(bytes, "AES"));
        }
        this.keys = List.copyOf(parsed);
    }

    static Optional<ValueCipher> of(Optional<List<String>> keys) {
        return keys.filter(list -> !list.isEmpty()).map(ValueCipher::new);
    }

    String encrypt(String value, String entryKey) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, keys.get(0), new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(entryKey.getBytes(UTF_8));
            byte[] encrypted = cipher.doFinal(value.getBytes(UTF_8));
            byte[] out = new byte[IV_BYTES + encrypted.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(encrypted, 0, out, IV_BYTES, encrypted.length);
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The clear text, or empty if the value is not encrypted, is damaged or belongs to another entry or key. */
    Optional<String> decrypt(String value, String entryKey) {
        if (!value.startsWith(PREFIX)) {
            return Optional.empty();
        }
        byte[] in;
        try {
            in = Base64.getDecoder().decode(value.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        if (in.length <= IV_BYTES) {
            return Optional.empty();
        }
        for (SecretKeySpec key : keys) {
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, in, 0, IV_BYTES));
                cipher.updateAAD(entryKey.getBytes(UTF_8));
                return Optional.of(new String(cipher.doFinal(in, IV_BYTES, in.length - IV_BYTES), UTF_8));
            } catch (GeneralSecurityException e) {
                // try the next key
            }
        }
        return Optional.empty();
    }

    static boolean isEncrypted(String value) {
        return value.startsWith(PREFIX);
    }
}
