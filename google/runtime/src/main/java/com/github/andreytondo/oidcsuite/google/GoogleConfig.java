package com.github.andreytondo.oidcsuite.google;

import java.util.List;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Options specific to Google. The settings every provider has, such as {@code client-id}, go under
 * {@code quarkus.oidc-suite.providers.google}.
 */
@ConfigMapping(prefix = "quarkus.oidc-suite.google")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface GoogleConfig {

    /**
     * Google Workspace domains whose accounts may sign in. The domain is checked in the {@code hd} claim of
     * the ID token, so accounts of other domains, and personal ones, are refused. Any account may sign in
     * when this is not set.
     */
    Optional<List<String>> hostedDomains();

    /**
     * Whether the login asks for offline access, so Google issues a refresh token and the session can outlive
     * the ID token.
     */
    @WithDefault("false")
    boolean offlineAccess();
}
