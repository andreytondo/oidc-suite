package com.github.andreytondo.oidcsuite.core;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The settings of a provider that has no entry in the configuration: everything is left to the defaults. */
final class UnconfiguredProviderConfig implements ProviderConfig {

    static final UnconfiguredProviderConfig INSTANCE = new UnconfiguredProviderConfig();

    private UnconfiguredProviderConfig() {
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public Optional<String> authServerUrl() {
        return Optional.empty();
    }

    @Override
    public Optional<String> clientId() {
        return Optional.empty();
    }

    @Override
    public Optional<String> clientSecret() {
        return Optional.empty();
    }

    @Override
    public Optional<List<String>> scopes() {
        return Optional.empty();
    }

    @Override
    public boolean pkce() {
        return true;
    }

    @Override
    public Map<String, String> extraParams() {
        return Map.of();
    }

    @Override
    public Optional<List<String>> audience() {
        return Optional.empty();
    }

    @Override
    public Optional<String> rolesClaim() {
        return Optional.empty();
    }
}
