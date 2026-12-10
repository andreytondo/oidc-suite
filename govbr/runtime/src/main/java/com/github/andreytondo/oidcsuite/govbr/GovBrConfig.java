package com.github.andreytondo.oidcsuite.govbr;

import java.util.Optional;

import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/** Login com gov.br (Login Único). */
@ConfigMapping(prefix = "quarkus.oidc-suite.govbr")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface GovBrConfig extends ProviderConfig {

    /**
     * Which gov.br environment the application is registered in. Ignored when {@code auth-server-url} is set.
     */
    @WithDefault("staging")
    Environment environment();

    /**
     * Lowest account level that may sign in. Accounts below it are refused.
     */
    Optional<GovBrLevel> minimumLevel();

    enum Environment {
        STAGING("https://sso.staging.acesso.gov.br"),
        PRODUCTION("https://sso.acesso.gov.br");

        private final String authServerUrl;

        Environment(String authServerUrl) {
            this.authServerUrl = authServerUrl;
        }

        public String authServerUrl() {
            return authServerUrl;
        }
    }
}
