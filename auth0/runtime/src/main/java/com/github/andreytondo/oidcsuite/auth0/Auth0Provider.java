package com.github.andreytondo.oidcsuite.auth0;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.Claims;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.security.identity.SecurityIdentity;

/**
 * Sign in with Auth0. The roles live in a namespaced claim of the application's choosing, which is read from
 * the token as is, so no claim path syntax gets in the way of a URL.
 */
@ApplicationScoped
public class Auth0Provider implements OidcSuiteProvider {

    public static final String ID = "auth0";

    private final Auth0Config config;
    private final ProviderConfig common;

    @Inject
    Auth0Provider(Auth0Config config, OidcSuiteConfig suite) {
        this.config = config;
        this.common = suite.providers().getOrDefault(ID, ProviderConfig.unconfigured());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ProviderConfig config() {
        return common;
    }

    @Override
    public Optional<String> defaultAuthServerUrl() {
        return config.domain().map(domain -> {
            String base = domain.startsWith("http") ? domain : "https://" + domain;
            return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        });
    }

    @Override
    public List<String> defaultScopes() {
        List<String> scopes = new ArrayList<>(List.of("openid", "profile", "email"));
        if (config.offlineAccess()) {
            scopes.add("offline_access");
        }
        return scopes;
    }

    @Override
    public Map<String, String> authorizationParams() {
        return config.apiAudience().map(audience -> Map.of("audience", audience)).orElse(Map.of());
    }

    @Override
    public OidcSuiteUser toUser(SecurityIdentity identity) {
        OidcSuiteUser user = OidcSuiteUser.fromIdentity(ID, identity);
        if (!(identity.getPrincipal() instanceof JsonWebToken token)) {
            return user;
        }
        Optional<String> nickname = Claims.string(token, "nickname");
        if (nickname.isPresent()) {
            user = user.withAttribute("nickname", nickname.get());
        }
        if (config.rolesClaim().isPresent()) {
            user = user.withRoles(Claims.strings(token, config.rolesClaim().get()));
        }
        return user;
    }
}
