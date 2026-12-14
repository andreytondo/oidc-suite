package com.github.andreytondo.oidcsuite.auth0;

import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Options specific to Auth0. The settings every provider has, such as {@code client-id}, go under
 * {@code quarkus.oidc-suite.providers.auth0}.
 */
@ConfigMapping(prefix = "quarkus.oidc-suite.auth0")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface Auth0Config {

    /**
     * The Auth0 domain, such as {@code minha-empresa.us.auth0.com}, or a custom domain. It gives the
     * {@code auth-server-url}, unless that one is set.
     */
    Optional<String> domain();

    /**
     * The identifier of the API the access tokens are for. It is sent as the {@code audience} parameter of the
     * login; without it Auth0 issues opaque access tokens that only work at its {@code /userinfo}.
     */
    Optional<String> apiAudience();

    /**
     * The claim that carries the roles of the user, such as {@code https://minha-app.example/roles}. Auth0 puts
     * custom claims in the tokens only under a namespace, through an Action that adds them.
     */
    Optional<String> rolesClaim();

    /**
     * Whether the login asks for {@code offline_access}, so Auth0 issues a refresh token.
     */
    @WithDefault("false")
    boolean offlineAccess();
}
