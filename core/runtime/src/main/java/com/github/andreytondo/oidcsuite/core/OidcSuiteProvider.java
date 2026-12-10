package com.github.andreytondo.oidcsuite.core;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.quarkus.oidc.OidcTenantConfigBuilder;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;

/**
 * An identity provider of the suite. A provider extension implements it as a CDI bean; providers
 * without an extension are built from {@link OidcSuiteConfig#providers()}.
 * <p>
 * Values from {@link #config()} win over the defaults declared here.
 */
public interface OidcSuiteProvider {

    /** Stable identifier, used in paths, tenant ids and cookie names. */
    String id();

    ProviderConfig config();

    default Optional<String> defaultAuthServerUrl() {
        return Optional.empty();
    }

    default List<String> defaultScopes() {
        return List.of("openid", "profile", "email");
    }

    /** Parameters this provider always adds to the authorization request. */
    default Map<String, String> authorizationParams() {
        return Map.of();
    }

    /** The values the {@code iss} claim of this provider's tokens may take. */
    default Set<String> issuers() {
        return config().authServerUrl().or(this::defaultAuthServerUrl).map(Set::of).orElse(Set.of());
    }

    /** Last chance to adjust the tenant handed to {@code quarkus-oidc}. */
    default void customize(OidcTenantConfigBuilder tenant) {
    }

    default OidcSuiteUser toUser(SecurityIdentity identity) {
        return OidcSuiteUser.fromIdentity(id(), identity);
    }

    /** Completes the user with data fetched from the provider, such as reliability levels. */
    default Uni<OidcSuiteUser> enrich(OidcSuiteUser user, SecurityIdentity identity) {
        return Uni.createFrom().item(user);
    }
}
