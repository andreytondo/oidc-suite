package com.github.andreytondo.oidcsuite.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PkceTest {

    // Test vector from RFC 7636, appendix B.
    private static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
    private static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    @Test
    void derivesTheS256ChallengeFromTheVerifier() {
        assertEquals(CHALLENGE, Pkce.challengeFor(VERIFIER));
    }

    @Test
    void acceptsMatchingVerifier() {
        assertTrue(Pkce.matches(VERIFIER, CHALLENGE));
    }

    @Test
    void rejectsDifferentVerifier() {
        assertFalse(Pkce.matches("a".repeat(43), CHALLENGE));
    }

    @Test
    void rejectsMissingOrMalformedVerifier() {
        assertFalse(Pkce.matches(null, CHALLENGE));
        assertFalse(Pkce.matches("too-short", CHALLENGE));
    }
}
