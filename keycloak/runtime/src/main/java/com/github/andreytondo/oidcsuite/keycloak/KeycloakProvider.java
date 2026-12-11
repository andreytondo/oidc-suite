package com.github.andreytondo.oidcsuite.keycloak;

import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.security.identity.SecurityIdentity;

/**
 * Sign in with a Keycloak realm. The roles of the realm and of the client already reach the user, because
 * {@code quarkus-oidc} reads Keycloak's {@code realm_access} and {@code resource_access} claims by default; they
 * must be in the token that carries the identity, so the {@code roles} client scope has to add them to the ID
 * token.
 */
@ApplicationScoped
public class KeycloakProvider implements OidcSuiteProvider {

    public static final String ID = "keycloak";

    private final KeycloakConfig config;
    private final ProviderConfig common;

    @Inject
    KeycloakProvider(KeycloakConfig config, OidcSuiteConfig suite) {
        this.config = config;
        this.common = suite.providers().getOrDefault(ID, ProviderConfig.unconfigured());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ProviderConfig config() {
        return common;
    }

    @Override
    public Optional<String> defaultAuthServerUrl() {
        if (config.url().isEmpty() || config.realm().isEmpty()) {
            return Optional.empty();
        }
        String base = config.url().get();
        return Optional.of((base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + "/realms/"
                + config.realm().get());
    }

    @Override
    public OidcSuiteUser toUser(SecurityIdentity identity) {
        OidcSuiteUser user = OidcSuiteUser.fromIdentity(ID, identity);
        if (!(identity.getPrincipal() instanceof JsonWebToken token)) {
            return user;
        }
        for (String claim : List.of("preferred_username", "given_name", "family_name")) {
            Object value = token.getClaim(claim);
            if (value != null) {
                user = user.withAttribute(claim, value.toString());
            }
        }
        return user;
    }
}
