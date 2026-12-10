package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class ProviderSelectorTest {

    @Test
    void readsTheProviderSegmentOfThePath() {
        assertEquals(Optional.of("google"), ProviderSelector.providerIdIn("/auth", "/auth/google/callback"));
        assertEquals(Optional.of("govbr"), ProviderSelector.providerIdIn("/auth", "/auth/govbr"));
    }

    @Test
    void ignoresPathsOutsideTheRootPath() {
        assertEquals(Optional.empty(), ProviderSelector.providerIdIn("/auth", "/auth"));
        assertEquals(Optional.empty(), ProviderSelector.providerIdIn("/auth", "/auth/"));
        assertEquals(Optional.empty(), ProviderSelector.providerIdIn("/auth", "/authors/google"));
        assertEquals(Optional.empty(), ProviderSelector.providerIdIn("/auth", "/api/google"));
    }

    @Test
    void readsTheIssuerOfABearerJwt() {
        String header = "Bearer " + jwtWithPayload("{\"iss\":\"https://accounts.google.com\"}");

        assertEquals(Optional.of("https://accounts.google.com"), ProviderSelector.issuerOf(header));
    }

    @Test
    void ignoresCredentialsThatAreNotJwts() {
        assertEquals(Optional.empty(), ProviderSelector.issuerOf(null));
        assertEquals(Optional.empty(), ProviderSelector.issuerOf("Basic abc"));
        assertEquals(Optional.empty(), ProviderSelector.issuerOf("Bearer opaque-token"));
        assertEquals(Optional.empty(), ProviderSelector.issuerOf("Bearer a.!!!.c"));
        assertEquals(Optional.empty(), ProviderSelector.issuerOf("Bearer " + jwtWithPayload("{}")));
    }

    private static String jwtWithPayload(String json) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        return "e30." + encoder.encodeToString(json.getBytes(StandardCharsets.UTF_8)) + ".signature";
    }
}
