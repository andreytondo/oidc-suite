package com.github.andreytondo.oidcsuite.core;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigDocMapKey;
import io.quarkus.runtime.annotations.ConfigGroup;
import io.smallrye.config.WithDefault;

/**
 * Settings every provider shares, configured under {@code quarkus.oidc-suite.providers.<id>}. A provider
 * extension reads its entry from there and adds its own options under its own prefix.
 */
@ConfigGroup
public interface ProviderConfig {

    /** The settings of a provider that is not mentioned in the configuration. */
    static ProviderConfig unconfigured() {
        return UnconfiguredProviderConfig.INSTANCE;
    }

    /**
     * Whether the provider takes part in the suite.
     */
    @WithDefault("true")
    boolean enabled();

    /**
     * Base URL of the provider, from which the OpenID Connect discovery document is read.
     * Dedicated provider extensions supply a default.
     */
    Optional<String> authServerUrl();

    /**
     * Identifier of the application registered with the provider.
     */
    Optional<String> clientId();

    /**
     * Secret of the application registered with the provider.
     */
    Optional<String> clientSecret();

    /**
     * Scopes requested at login. Defaults to the ones the provider needs.
     */
    Optional<List<String>> scopes();

    /**
     * Whether the authorization code flow uses PKCE.
     */
    @WithDefault("true")
    boolean pkce();

    /**
     * Additional parameters sent on the authorization request.
     */
    @ConfigDocMapKey("param")
    Map<String, String> extraParams();

    /**
     * Values the {@code aud} claim of a token must contain for this provider to accept it, for ID tokens and
     * bearer tokens alike. Defaults to the {@code client-id}, so a token the provider issued to another
     * application is rejected. Set it when the provider's access tokens carry a different audience.
     */
    Optional<List<String>> audience();

    /**
     * Path of the claim holding the roles of the user, when the provider issues them.
     */
    Optional<String> rolesClaim();
}
