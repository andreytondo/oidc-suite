package com.github.andreytondo.oidcsuite.core;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A {@link ProviderConfig} for tests that need one without a configuration source. */
public record TestProviderConfig(
        boolean enabled,
        Optional<String> authServerUrl,
        Optional<String> clientId,
        Optional<String> clientSecret,
        Optional<List<String>> scopes,
        boolean pkce,
        Map<String, String> extraParams,
        Optional<String> rolesClaim,
        Optional<List<String>> audience) implements ProviderConfig {

    public static TestProviderConfig complete(String authServerUrl) {
        return new TestProviderConfig(true, Optional.of(authServerUrl), Optional.of("client"), Optional.of("secret"),
                Optional.empty(), true, Map.of(), Optional.empty(), Optional.empty());
    }

    public TestProviderConfig withClientId(Optional<String> clientId) {
        return new TestProviderConfig(enabled, authServerUrl, clientId, clientSecret, scopes, pkce, extraParams,
                rolesClaim, audience);
    }

    public TestProviderConfig withEnabled(boolean enabled) {
        return new TestProviderConfig(enabled, authServerUrl, clientId, clientSecret, scopes, pkce, extraParams,
                rolesClaim, audience);
    }

    public TestProviderConfig withAuthServerUrl(Optional<String> authServerUrl) {
        return new TestProviderConfig(enabled, authServerUrl, clientId, clientSecret, scopes, pkce, extraParams,
                rolesClaim, audience);
    }

    public TestProviderConfig withExtraParams(Map<String, String> extraParams) {
        return new TestProviderConfig(enabled, authServerUrl, clientId, clientSecret, scopes, pkce, extraParams,
                rolesClaim, audience);
    }

    public TestProviderConfig withRolesClaim(Optional<String> rolesClaim) {
        return new TestProviderConfig(enabled, authServerUrl, clientId, clientSecret, scopes, pkce, extraParams,
                rolesClaim, audience);
    }

    public TestProviderConfig withAudience(Optional<List<String>> audience) {
        return new TestProviderConfig(enabled, authServerUrl, clientId, clientSecret, scopes, pkce, extraParams,
                rolesClaim, audience);
    }
}
