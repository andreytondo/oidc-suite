package com.github.andreytondo.oidcsuite.entra;

import java.util.List;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Options specific to Microsoft Entra ID. The settings every provider has, such as {@code client-id}, go under
 * {@code quarkus.oidc-suite.providers.entra}.
 */
@ConfigMapping(prefix = "quarkus.oidc-suite.entra")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface EntraConfig {

    /**
     * The tenant users sign in to: its id or domain, for an application used by one organization, or
     * {@code organizations}, {@code consumers} or {@code common} for a multi-tenant application. Ignored when
     * {@code quarkus.oidc-suite.providers.entra.auth-server-url} is set.
     */
    @WithDefault("common")
    String tenant();

    /**
     * Ids of the tenants whose accounts may sign in, checked in the {@code tid} claim and in the issuer of the
     * ID token. When it is not set, a single-tenant application accepts only its own tenant and a multi-tenant
     * one accepts any.
     */
    Optional<List<String>> allowedTenants();

    /**
     * Whether the login asks for {@code offline_access}, so Entra issues a refresh token.
     */
    @WithDefault("false")
    boolean offlineAccess();
}
