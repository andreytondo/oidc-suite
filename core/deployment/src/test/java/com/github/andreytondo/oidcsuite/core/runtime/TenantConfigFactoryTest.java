package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;
import com.github.andreytondo.oidcsuite.core.TestProviderConfig;

import io.quarkus.oidc.OidcTenantConfig;
import io.quarkus.oidc.runtime.OidcTenantConfig.ApplicationType;
import io.quarkus.oidc.runtime.OidcTenantConfig.Authentication.CookieSameSite;

class TenantConfigFactoryTest {

    private static final TestProviderConfig CONFIG = TestProviderConfig.complete("https://idp.example.com");

    @Test
    void buildsAHybridTenantNamedAfterTheProvider() {
        OidcTenantConfig tenant = TenantConfigFactory.create(new GenericOidcProvider("keycloak", CONFIG), "/auth", "/");

        assertEquals(Optional.of("keycloak"), tenant.tenantId());
        assertEquals(ApplicationType.HYBRID, tenant.applicationType().orElseThrow());
        assertEquals(Optional.of("https://idp.example.com"), tenant.authServerUrl());
        assertEquals(Optional.of("client"), tenant.clientId());
        assertEquals(Optional.of("secret"), tenant.credentials().secret());
    }

    @Test
    void readsRolesFromTheConfiguredClaim() {
        TestProviderConfig withRoles = CONFIG.withRolesClaim(Optional.of("realm_access/roles"));

        OidcTenantConfig tenant = TenantConfigFactory.create(new GenericOidcProvider("keycloak", withRoles), "/auth", "/");

        assertEquals(Optional.of(List.of("realm_access/roles")), tenant.roles().roleClaimPath());
    }

    @Test
    void tokensMustBeAddressedToTheClientUnlessAnAudienceIsConfigured() {
        OidcTenantConfig defaults = TenantConfigFactory.create(new GenericOidcProvider("a", CONFIG), "/auth", "/");
        OidcTenantConfig custom = TenantConfigFactory.create(
                new GenericOidcProvider("a", CONFIG.withAudience(Optional.of(List.of("api", "account")))), "/auth", "/");

        assertEquals(Optional.of(List.of("client")), defaults.token().audience());
        assertEquals(Optional.of(List.of("api", "account")), custom.token().audience());
    }

    @Test
    void theSessionCookieIsLaxAndNotForcedSecureUnlessAskedTo() {
        OidcTenantConfig defaults = TenantConfigFactory.create(new GenericOidcProvider("a", CONFIG), "/auth", "/");
        OidcTenantConfig strict = TenantConfigFactory.create(new GenericOidcProvider("a", CONFIG), "/auth", "/", true,
                CookieSameSite.STRICT);

        assertEquals(CookieSameSite.LAX, defaults.authentication().cookieSameSite());
        assertFalse(defaults.authentication().cookieForceSecure());
        assertEquals(CookieSameSite.STRICT, strict.authentication().cookieSameSite());
        assertTrue(strict.authentication().cookieForceSecure());
    }

    @Test
    void callbackLivesUnderTheRootPathOfTheProvider() {
        OidcTenantConfig tenant = TenantConfigFactory.create(new GenericOidcProvider("keycloak", CONFIG), "/login", "/");

        assertEquals(Optional.of("/login/keycloak/callback"), tenant.authentication().redirectPath());
        assertEquals(Optional.of(true), tenant.authentication().pkceRequired());
    }

    @Test
    void usesTheDefaultScopesUnlessConfigured() {
        OidcTenantConfig defaults = TenantConfigFactory.create(new GenericOidcProvider("a", CONFIG), "/auth", "/");
        OidcTenantConfig configured = TenantConfigFactory.create(new GenericOidcProvider("a",
                new TestProviderConfig(true, CONFIG.authServerUrl(), CONFIG.clientId(), CONFIG.clientSecret(),
                        Optional.of(List.of("openid", "custom")), true, Map.of(), Optional.empty(), Optional.empty())),
                "/auth", "/");

        assertEquals(List.of("openid", "profile", "email"), defaults.authentication().scopes().orElseThrow());
        assertEquals(List.of("openid", "custom"), configured.authentication().scopes().orElseThrow());
    }

    @Test
    void configuredParamsOverrideTheOnesOfTheProvider() {
        OidcSuiteProvider provider = new OidcSuiteProvider() {
            @Override
            public String id() {
                return "google";
            }

            @Override
            public ProviderConfig config() {
                return CONFIG.withExtraParams(Map.of("prompt", "none"));
            }

            @Override
            public Map<String, String> authorizationParams() {
                return Map.of("prompt", "consent", "access_type", "offline");
            }
        };

        OidcTenantConfig tenant = TenantConfigFactory.create(provider, "/auth", "/");

        assertEquals(Map.of("prompt", "none", "access_type", "offline"), tenant.authentication().extraParams());
    }

    @Test
    void usesTheDefaultAuthServerUrlOfTheProvider() {
        OidcSuiteProvider provider = new OidcSuiteProvider() {
            @Override
            public String id() {
                return "google";
            }

            @Override
            public ProviderConfig config() {
                return CONFIG.withAuthServerUrl(Optional.empty());
            }

            @Override
            public Optional<String> defaultAuthServerUrl() {
                return Optional.of("https://accounts.google.com");
            }
        };

        assertEquals(Optional.of("https://accounts.google.com"),
                TenantConfigFactory.create(provider, "/auth", "/").authServerUrl());
    }
}
