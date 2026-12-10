package com.github.andreytondo.oidcsuite.core;

import io.quarkus.runtime.annotations.ConfigGroup;
import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/** Settings that are fixed when the application is built. */
@ConfigMapping(prefix = "quarkus.oidc-suite")
@ConfigRoot(phase = ConfigPhase.BUILD_TIME)
public interface OidcSuiteBuildTimeConfig {

    /**
     * The fake identity provider started in dev and test mode for providers that have neither a
     * {@code client-id} nor an {@code auth-server-url}.
     */
    DevServices devServices();

    @ConfigGroup
    interface DevServices {

        /**
         * Whether the fake identity provider is started.
         */
        @WithDefault("true")
        boolean enabled();
    }
}
