package com.github.andreytondo.oidcsuite.okta;

import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Options specific to Okta. The settings every provider has, such as {@code client-id}, go under
 * {@code quarkus.oidc-suite.providers.okta}.
 */
@ConfigMapping(prefix = "quarkus.oidc-suite.okta")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface OktaConfig {

    /**
     * The Okta domain, such as {@code dev-123456.okta.com}. Together with {@code authorization-server} it gives
     * the {@code auth-server-url}, unless that one is set.
     */
    Optional<String> domain();

    /**
     * The id of the authorization server users sign in to. {@code default} is the one every Okta account
     * has; {@code org} is the organization authorization server, which cannot issue tokens for your own APIs.
     */
    @WithDefault("default")
    String authorizationServer();

    /**
     * Whether the login asks for {@code offline_access}, so Okta issues a refresh token.
     */
    @WithDefault("false")
    boolean offlineAccess();

    /**
     * Whether the login asks for the {@code groups} scope, which puts the groups of the user in the ID token.
     * The authorization server needs a {@code groups} claim and scope for that; without them Okta refuses the
     * login, so it is off by default.
     */
    @WithDefault("false")
    boolean groupsScope();
}
