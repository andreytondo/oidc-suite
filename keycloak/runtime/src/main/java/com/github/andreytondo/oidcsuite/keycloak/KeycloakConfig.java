package com.github.andreytondo.oidcsuite.keycloak;

import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;

/**
 * Options specific to Keycloak. The settings every provider has, such as {@code client-id}, go under
 * {@code quarkus.oidc-suite.providers.keycloak}.
 */
@ConfigMapping(prefix = "quarkus.oidc-suite.keycloak")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface KeycloakConfig {

    /**
     * Base URL of the Keycloak server, such as {@code https://sso.example.com}. Together with {@code realm} it
     * gives the {@code auth-server-url}, unless that one is set.
     */
    Optional<String> url();

    /**
     * The realm users sign in to.
     */
    Optional<String> realm();
}
