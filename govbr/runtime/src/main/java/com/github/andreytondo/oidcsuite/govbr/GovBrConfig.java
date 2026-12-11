package com.github.andreytondo.oidcsuite.govbr;

import java.time.Duration;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigGroup;
import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Options specific to gov.br. The settings every provider has, such as {@code client-id}, go under
 * {@code quarkus.oidc-suite.providers.govbr}.
 */
@ConfigMapping(prefix = "quarkus.oidc-suite.govbr")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface GovBrConfig {

    /**
     * Which gov.br environment the application is registered in. Ignored when
     * {@code quarkus.oidc-suite.providers.govbr.auth-server-url} is set.
     */
    @WithDefault("staging")
    Environment environment();

    /**
     * Lowest account level that may sign in. Accounts below it are refused.
     */
    Optional<GovBrLevel> minimumLevel();

    /**
     * Base URL of the gov.br APIs (companies). Defaults to the one of the {@code environment}.
     */
    Optional<String> apiUrl();

    /**
     * How long a call to the gov.br APIs (photo, companies) may take before it is given up.
     */
    @WithDefault("PT5S")
    Duration apiTimeout();

    /**
     * Access to the companies (CNPJ) linked to the citizen.
     */
    Companies companies();

    @ConfigGroup
    interface Companies {

        /**
         * Whether the login asks for the {@code govbr_empresa} scope, which {@code GovBrApi.companies}
         * needs.
         */
        @WithDefault("false")
        boolean enabled();
    }

    enum Environment {
        STAGING("https://sso.staging.acesso.gov.br", "https://api.staging.acesso.gov.br"),
        PRODUCTION("https://sso.acesso.gov.br", "https://api.acesso.gov.br");

        private final String authServerUrl;
        private final String apiUrl;

        Environment(String authServerUrl, String apiUrl) {
            this.authServerUrl = authServerUrl;
            this.apiUrl = apiUrl;
        }

        public String apiUrl() {
            return apiUrl;
        }

        public String authServerUrl() {
            return authServerUrl;
        }
    }
}
