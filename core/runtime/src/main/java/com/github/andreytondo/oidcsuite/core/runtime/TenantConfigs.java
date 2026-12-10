package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;

import io.quarkus.oidc.OidcTenantConfig;
import io.quarkus.oidc.runtime.OidcTenantConfig.Authentication.CookieSameSite;

/** The {@code quarkus-oidc} tenant of each provider, built once at startup. */
@ApplicationScoped
public class TenantConfigs {

    private final Map<String, OidcTenantConfig> byProvider = new LinkedHashMap<>();

    private final OidcTenantConfig app;

    @Inject
    TenantConfigs(ProviderRegistry providers, OidcSuiteConfig config, AppJwt appJwt) {
        this.app = appJwt.enabled() ? appJwt.tenant() : null;
        for (OidcSuiteProvider provider : providers.all()) {
            byProvider.put(provider.id(), TenantConfigFactory.create(provider, config.rootPath(),
                    config.postLogoutRedirect(), config.sessionCookie().forceSecure(),
                    CookieSameSite.valueOf(config.sessionCookie().sameSite().name())));
        }
    }

    Optional<OidcTenantConfig> find(String providerId) {
        return Optional.ofNullable(byProvider.get(providerId));
    }

    /** The tenant that verifies the application's own tokens; only meaningful when they are enabled. */
    OidcTenantConfig app() {
        return app;
    }

    Collection<OidcTenantConfig> all() {
        return byProvider.values();
    }
}
