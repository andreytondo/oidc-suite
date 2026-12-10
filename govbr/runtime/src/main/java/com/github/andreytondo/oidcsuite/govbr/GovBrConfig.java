package com.github.andreytondo.oidcsuite.govbr;

import java.util.Optional;

import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.runtime.annotations.ConfigGroup;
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

    /**
     * Base URL of the gov.br APIs (companies). Defaults to the one of the {@code environment}.
     */
    Optional<String> apiUrl();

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
