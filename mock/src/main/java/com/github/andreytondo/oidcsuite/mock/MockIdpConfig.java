package com.github.andreytondo.oidcsuite.mock;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Settings of a {@link MockIdp}: the single registered client and the users that can sign in. */
public record MockIdpConfig(MockProfile profile, String clientId, String clientSecret, List<MockUser> users) {

    public static final String DEFAULT_CLIENT_ID = "mock-client";
    public static final String DEFAULT_CLIENT_SECRET = "mock-client-secret-0123456789abcdef";

    public MockIdpConfig {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(clientId, "clientId");
        Objects.requireNonNull(clientSecret, "clientSecret");
        if (users.isEmpty()) {
            throw new IllegalArgumentException("At least one user is required");
        }
        users = List.copyOf(users);
    }

    public static MockIdpConfig defaults(MockProfile profile) {
        return new MockIdpConfig(profile, DEFAULT_CLIENT_ID, DEFAULT_CLIENT_SECRET, profile.defaultUsers());
    }

    public MockIdpConfig withCredentials(String clientId, String clientSecret) {
        return new MockIdpConfig(profile, clientId, clientSecret, users);
    }

    public MockIdpConfig withUsers(List<MockUser> users) {
        return new MockIdpConfig(profile, clientId, clientSecret, users);
    }

    Optional<MockUser> findUser(String subject) {
        return users.stream().filter(user -> user.subject().equals(subject)).findFirst();
    }
}
