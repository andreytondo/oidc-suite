package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RedirectPolicyTest {

    private final RedirectPolicy policy = new RedirectPolicy(List.of("https://app.example.com"), "/home");

    @Test
    void absentTargetUsesTheFallback() {
        assertEquals("/home", policy.resolve(null));
        assertEquals("/home", policy.resolve(" "));
    }

    @Test
    void localPathsAreKept() {
        assertEquals("/orders?id=1", policy.resolve("/orders?id=1"));
    }

    @Test
    void allowlistedOriginsAreKept() {
        assertEquals("https://app.example.com/orders", policy.resolve("https://app.example.com/orders"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "https://evil.example", "//evil.example", "/\\evil.example", "javascript:alert(1)",
            "https://app.example.com@evil.example", "https://app.example.com.evil.example", "orders", "/a\nb" })
    void everythingElseUsesTheFallback(String target) {
        assertEquals("/home", policy.resolve(target));
    }
}
