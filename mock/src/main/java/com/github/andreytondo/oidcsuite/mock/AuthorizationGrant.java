package com.github.andreytondo.oidcsuite.mock;

import java.time.Instant;

/** An authorization code that was issued to a user and not redeemed yet. */
record AuthorizationGrant(MockUser user, AuthorizationRequest request, Instant expiresAt) {

    boolean isValidAt(Instant instant) {
        return instant.isBefore(expiresAt);
    }
}
