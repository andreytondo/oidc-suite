package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.Base64;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;

import io.quarkus.oidc.OidcTenantConfig;
import io.quarkus.oidc.runtime.OidcUtils;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

/**
 * Decides which provider a request belongs to: by the provider segment of the path, then by an existing
 * session, then by the issuer of a bearer token, and finally the configured default.
 */
@ApplicationScoped
public class ProviderSelector {

    private static final String BEARER_PREFIX = "Bearer ";

    private final ProviderRegistry providers;
    private final TenantConfigs tenants;
    private final OidcSuiteConfig config;

    @Inject
    ProviderSelector(ProviderRegistry providers, TenantConfigs tenants, OidcSuiteConfig config) {
        this.providers = providers;
        this.tenants = tenants;
        this.config = config;
    }

    Optional<OidcSuiteProvider> select(RoutingContext context) {
        return providerIdIn(config.rootPath(), context.normalizedPath()).flatMap(providers::find)
                .or(() -> fromSession(context))
                .or(() -> issuerOf(context.request().getHeader(HttpHeaders.AUTHORIZATION)).flatMap(providers::findByIssuer))
                .or(() -> config.defaultProvider().flatMap(providers::find));
    }

    private Optional<OidcSuiteProvider> fromSession(RoutingContext context) {
        return tenants.all().stream()
                .filter(tenant -> OidcUtils.getSessionCookie(context, tenant) != null)
                .findFirst()
                .flatMap(OidcTenantConfig::tenantId)
                .flatMap(providers::find);
    }

    static Optional<String> providerIdIn(String rootPath, String path) {
        String prefix = rootPath + "/";
        if (!path.startsWith(prefix)) {
            return Optional.empty();
        }
        String id = path.substring(prefix.length()).split("/", 2)[0];
        return id.isEmpty() ? Optional.empty() : Optional.of(id);
    }

    /** Reads the {@code iss} claim of a JWT without verifying it; it only routes the request. */
    static Optional<String> issuerOf(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }
        String[] parts = authorizationHeader.substring(BEARER_PREFIX.length()).split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            return Optional.ofNullable(new JsonObject(io.vertx.core.buffer.Buffer.buffer(payload)).getString("iss"));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Reads the {@code kid} header of a JWT without verifying it; it only picks which key verifies the token. */
    static String keyIdOf(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String[] parts = authorizationHeader.substring(BEARER_PREFIX.length()).split("\\.");
        if (parts.length != 3) {
            return null;
        }
        try {
            byte[] header = Base64.getUrlDecoder().decode(parts[0]);
            return new JsonObject(io.vertx.core.buffer.Buffer.buffer(header)).getString("kid");
        } catch (RuntimeException e) {
            return null;
        }
    }
}
