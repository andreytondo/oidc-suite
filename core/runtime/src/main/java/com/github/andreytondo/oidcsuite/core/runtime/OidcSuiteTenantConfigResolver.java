package com.github.andreytondo.oidcsuite.core.runtime;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;

import io.quarkus.oidc.OidcRequestContext;
import io.quarkus.oidc.OidcTenantConfig;
import io.quarkus.oidc.TenantConfigResolver;
import io.smallrye.mutiny.Uni;
import io.vertx.ext.web.RoutingContext;

/** Hands {@code quarkus-oidc} the tenant of the provider a request belongs to. */
@ApplicationScoped
public class OidcSuiteTenantConfigResolver implements TenantConfigResolver {

    private final ProviderSelector selector;
    private final TenantConfigs tenants;

    @Inject
    OidcSuiteTenantConfigResolver(ProviderSelector selector, TenantConfigs tenants) {
        this.selector = selector;
        this.tenants = tenants;
    }

    @Override
    public Uni<OidcTenantConfig> resolve(RoutingContext context, OidcRequestContext<OidcTenantConfig> requestContext) {
        return Uni.createFrom().item(selector.select(context)
                .map(OidcSuiteProvider::id)
                .flatMap(tenants::find)
                .orElse(null));
    }
}
