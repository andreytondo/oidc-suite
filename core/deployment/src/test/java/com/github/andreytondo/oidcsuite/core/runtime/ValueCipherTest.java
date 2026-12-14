package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class ValueCipherTest {

    private static String key(int seed) {
        byte[] bytes = new byte[32];
        java.util.Arrays.fill(bytes, (byte) seed);
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void roundTripsAndHidesTheValue() {
        ValueCipher cipher = new ValueCipher(List.of(key(1)));
        String sealed = cipher.encrypt("{\"email\":\"maria@example.com\"}", "k");

        assertFalse(sealed.contains("maria"));
        assertEquals(Optional.of("{\"email\":\"maria@example.com\"}"), cipher.decrypt(sealed, "k"));
    }

    @Test
    void theSameValueEncryptsDifferentlyEachTime() {
        ValueCipher cipher = new ValueCipher(List.of(key(1)));
        assertFalse(cipher.encrypt("v", "k").equals(cipher.encrypt("v", "k")));
    }

    @Test
    void anEntryCopiedUnderAnotherKeyDoesNotDecrypt() {
        ValueCipher cipher = new ValueCipher(List.of(key(1)));
        assertTrue(cipher.decrypt(cipher.encrypt("v", "a"), "b").isEmpty());
    }

    @Test
    void aKeyCanBeReplacedWithoutLosingTheOldEntries() {
        String old = new ValueCipher(List.of(key(1))).encrypt("v", "k");
        ValueCipher rotated = new ValueCipher(List.of(key(2), key(1)));

        assertEquals(Optional.of("v"), rotated.decrypt(old, "k"));
        assertTrue(new ValueCipher(List.of(key(2))).decrypt(old, "k").isEmpty());
    }

    @Test
    void damagedOrClearValuesAreMisses() {
        ValueCipher cipher = new ValueCipher(List.of(key(1)));
        String sealed = cipher.encrypt("v", "k");
        String tampered = sealed.substring(0, sealed.length() - 4) + "AAAA";

        assertTrue(cipher.decrypt(tampered, "k").isEmpty());
        assertTrue(cipher.decrypt("{\"email\":\"x\"}", "k").isEmpty());
        assertTrue(cipher.decrypt("enc1:!!!", "k").isEmpty());
        assertTrue(cipher.decrypt("enc1:", "k").isEmpty());
    }

    @Test
    void aBadKeyIsRefusedAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> new ValueCipher(List.of("not base64!")));
        assertThrows(IllegalArgumentException.class,
                () -> new ValueCipher(List.of(Base64.getEncoder().encodeToString(new byte[16]))));
    }
}
