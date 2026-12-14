package com.github.andreytondo.oidcsuite.okta;

import java.util.ArrayList;
import java.util.List;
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
 * Sign in with Okta. {@code quarkus-oidc} reads the {@code groups} claim as roles by default, so the groups of
 * the user reach {@link OidcSuiteUser#roles()} as long as the authorization server puts them in the ID token.
 */
@ApplicationScoped
public class OktaProvider implements OidcSuiteProvider {

    public static final String ID = "okta";

    private final OktaConfig config;
    private final ProviderConfig common;

    @Inject
    OktaProvider(OktaConfig config, OidcSuiteConfig suite) {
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
            base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
            return "org".equals(config.authorizationServer()) ? base : base + "/oauth2/" + config.authorizationServer();
        });
    }

    @Override
    public List<String> defaultScopes() {
        List<String> scopes = new ArrayList<>(List.of("openid", "profile", "email"));
        if (config.offlineAccess()) {
            scopes.add("offline_access");
        }
        if (config.groupsScope()) {
            scopes.add("groups");
        }
        return scopes;
    }

    @Override
    public OidcSuiteUser toUser(SecurityIdentity identity) {
        OidcSuiteUser user = OidcSuiteUser.fromIdentity(ID, identity);
        if (!(identity.getPrincipal() instanceof JsonWebToken token)) {
            return user;
        }
        for (String claim : List.of("preferred_username", "given_name", "family_name", "locale")) {
            Optional<String> value = Claims.string(token, claim);
            if (value.isPresent()) {
                user = user.withAttribute(claim, value.get());
            }
        }
        return user;
    }
}
