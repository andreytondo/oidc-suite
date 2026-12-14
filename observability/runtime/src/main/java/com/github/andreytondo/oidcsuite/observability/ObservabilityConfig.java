package com.github.andreytondo.oidcsuite.observability;

import java.time.Duration;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/** Options of the metrics and health check of the suite. */
@ConfigMapping(prefix = "quarkus.oidc-suite.observability")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface ObservabilityConfig {

    /**
     * How long the answer of the provider health check is reused, so that a probe that runs every few seconds
     * does not become a request to every identity provider every few seconds.
     */
    @WithDefault("PT30S")
    Duration healthCacheTtl();
}
