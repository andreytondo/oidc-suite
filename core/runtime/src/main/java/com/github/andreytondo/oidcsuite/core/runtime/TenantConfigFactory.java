package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.LinkedHashMap;
import java.util.Map;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.oidc.OidcTenantConfig;
import io.quarkus.oidc.OidcTenantConfigBuilder;
import io.quarkus.oidc.runtime.OidcTenantConfig.ApplicationType;

/** Turns a provider into the {@code quarkus-oidc} tenant that authenticates its users. */
final class TenantConfigFactory {

    private TenantConfigFactory() {
    }

    static OidcTenantConfig create(OidcSuiteProvider provider, String rootPath, String postLogoutPath) {
        ProviderConfig config = provider.config();
        OidcTenantConfigBuilder tenant = OidcTenantConfig.builder()
                .tenantId(provider.id())
                .applicationType(ApplicationType.HYBRID)
                .authServerUrl(config.authServerUrl().or(provider::defaultAuthServerUrl).orElseThrow())
                .clientId(config.clientId().orElseThrow());
        config.clientSecret().ifPresent(tenant::credentials);
        config.rolesClaim().ifPresent(claim -> tenant.roles().roleClaimPath(claim).end());
        tenant.authentication()
                .redirectPath(rootPath + "/" + provider.id() + "/callback")
                .restorePathAfterRedirect(true)
                .pkceRequired(config.pkce())
                .scopes(config.scopes().orElseGet(provider::defaultScopes))
                .extraParams(authorizationParams(provider))
                .end();
        tenant.logout().path(rootPath + "/" + provider.id() + "/logout").postLogoutPath(postLogoutPath).end();
        provider.customize(tenant);
        return tenant.build();
    }

    private static Map<String, String> authorizationParams(OidcSuiteProvider provider) {
        Map<String, String> params = new LinkedHashMap<>(provider.authorizationParams());
        params.putAll(provider.config().extraParams());
        return params;
    }
}
