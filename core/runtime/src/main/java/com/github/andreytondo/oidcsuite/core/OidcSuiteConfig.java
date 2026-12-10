package com.github.andreytondo.oidcsuite.core;

import java.util.Map;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigDocMapKey;
import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/** Configuration shared by all providers of the suite. */
@ConfigMapping(prefix = "quarkus.oidc-suite")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface OidcSuiteConfig {

    /**
     * Path under which the suite serves its endpoints. The callback of each provider is
     * {@code <root-path>/<provider>/callback}.
     */
    @WithDefault("/auth")
    String rootPath();

    /**
     * Provider used for requests that cannot be tied to one by path, session or token issuer.
     */
    Optional<String> defaultProvider();

    /**
     * Providers configured by properties only, for identity providers without a dedicated extension.
     */
    @ConfigDocMapKey("provider")
    Map<String, ProviderConfig> providers();
}
