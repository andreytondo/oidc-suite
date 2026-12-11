package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.oidc.OidcTenantConfig;
import io.quarkus.oidc.OidcTenantConfigBuilder;
import io.quarkus.oidc.runtime.OidcTenantConfig.ApplicationType;
import io.quarkus.oidc.runtime.OidcTenantConfig.Authentication.CookieSameSite;

/** Turns a provider into the {@code quarkus-oidc} tenant that authenticates its users. */
final class TenantConfigFactory {

    private TenantConfigFactory() {
    }

    static OidcTenantConfig create(OidcSuiteProvider provider, String rootPath, String postLogoutPath) {
        return create(provider, rootPath, postLogoutPath, false, CookieSameSite.LAX);
    }

    static OidcTenantConfig create(OidcSuiteProvider provider, String rootPath, String postLogoutPath,
            boolean cookieForceSecure, CookieSameSite cookieSameSite) {
        ProviderConfig config = provider.config();
        OidcTenantConfigBuilder tenant = OidcTenantConfig.builder()
                .tenantId(provider.id())
                .applicationType(ApplicationType.HYBRID)
                .authServerUrl(config.authServerUrl().or(provider::defaultAuthServerUrl).orElseThrow())
                .clientId(config.clientId().orElseThrow());
        config.clientSecret().ifPresent(tenant::credentials);
        tenant.token().audience(audience(config).toArray(String[]::new)).end();
        config.rolesClaim().ifPresent(claim -> tenant.roles().roleClaimPath(claim).end());
        tenant.authentication()
                .redirectPath(rootPath + "/" + provider.id() + "/callback")
                .restorePathAfterRedirect(true)
                .pkceRequired(config.pkce())
                .cookieForceSecure(cookieForceSecure)
                .cookieSameSite(cookieSameSite)
                .scopes(config.scopes().orElseGet(provider::defaultScopes))
                .extraParams(authorizationParams(provider))
                .end();
        tenant.logout().path(rootPath + "/" + provider.id() + "/logout").postLogoutPath(postLogoutPath).end();
        provider.customize(tenant);
        return tenant.build();
    }

    private static List<String> audience(ProviderConfig config) {
        return config.audience().filter(values -> !values.isEmpty())
                .orElseGet(() -> List.of(config.clientId().orElseThrow()));
    }

    private static Map<String, String> authorizationParams(OidcSuiteProvider provider) {
        Map<String, String> params = new LinkedHashMap<>(provider.authorizationParams());
        params.putAll(provider.config().extraParams());
        return params;
    }
}
