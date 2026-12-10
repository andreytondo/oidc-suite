package com.github.andreytondo.oidcsuite.mock;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Settings of a {@link MockIdp}: the single registered client, the users that can sign in and how long the
 * tokens it issues stay valid.
 */
public record MockIdpConfig(MockProfile profile, String clientId, String clientSecret, List<MockUser> users,
        Duration tokenLifetime) {

    public static final String DEFAULT_CLIENT_ID = "mock-client";
    public static final String DEFAULT_CLIENT_SECRET = "mock-client-secret-0123456789abcdef";
    public static final Duration DEFAULT_TOKEN_LIFETIME = Duration.ofHours(1);

    public MockIdpConfig {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(clientId, "clientId");
        Objects.requireNonNull(clientSecret, "clientSecret");
        if (users.isEmpty()) {
            throw new IllegalArgumentException("At least one user is required");
        }
        if (tokenLifetime.isZero() || tokenLifetime.isNegative()) {
            throw new IllegalArgumentException("tokenLifetime must be positive");
        }
        users = List.copyOf(users);
    }

    public static MockIdpConfig defaults(MockProfile profile) {
        return new MockIdpConfig(profile, DEFAULT_CLIENT_ID, DEFAULT_CLIENT_SECRET, profile.defaultUsers(),
                DEFAULT_TOKEN_LIFETIME);
    }

    public MockIdpConfig withCredentials(String clientId, String clientSecret) {
        return new MockIdpConfig(profile, clientId, clientSecret, users, tokenLifetime);
    }

    public MockIdpConfig withUsers(List<MockUser> users) {
        return new MockIdpConfig(profile, clientId, clientSecret, users, tokenLifetime);
    }

    public MockIdpConfig withTokenLifetime(Duration tokenLifetime) {
        return new MockIdpConfig(profile, clientId, clientSecret, users, tokenLifetime);
    }

    Optional<MockUser> findUser(String subject) {
        return users.stream().filter(user -> user.subject().equals(subject)).findFirst();
    }
}
