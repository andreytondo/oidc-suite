package com.github.andreytondo.oidcsuite.google;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.LoginDeniedException;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.oidc.OidcTenantConfigBuilder;
import io.quarkus.oidc.runtime.builders.TokenConfigBuilder;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;

/**
 * Sign in with Google. Google names its issuer {@code https://accounts.google.com} in the discovery document
 * but may put {@code accounts.google.com} in a token, so the issuer is checked here against both spellings.
 */
@ApplicationScoped
public class GoogleProvider implements OidcSuiteProvider {

    public static final String ID = "google";

    private static final String DEFAULT_ISSUER = "https://accounts.google.com";
    private static final String BARE_ISSUER = "accounts.google.com";
    private static final String HOSTED_DOMAIN = "hd";

    private final GoogleConfig config;
    private final ProviderConfig common;

    @Inject
    GoogleProvider(GoogleConfig config, OidcSuiteConfig suite) {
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
        return Optional.of(DEFAULT_ISSUER);
    }

    @Override
    public Set<String> issuers() {
        return Stream.concat(Stream.of(DEFAULT_ISSUER, BARE_ISSUER), common.authServerUrl().stream())
                .map(GoogleProvider::withoutTrailingSlash)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public Map<String, String> authorizationParams() {
        Map<String, String> params = new LinkedHashMap<>();
        config.hostedDomains().filter(domains -> !domains.isEmpty())
                .ifPresent(domains -> params.put(HOSTED_DOMAIN, domains.size() == 1 ? domains.getFirst() : "*"));
        if (config.offlineAccess()) {
            params.put("access_type", "offline");
            params.put("prompt", "consent");
        }
        return params;
    }

    @Override
    public void customize(OidcTenantConfigBuilder tenant) {
        TokenConfigBuilder token = tenant.token().issuer("any");
        if (config.offlineAccess()) {
            token.refreshExpired(true);
        }
        token.end();
    }

    @Override
    public OidcSuiteUser toUser(SecurityIdentity identity) {
        OidcSuiteUser user = OidcSuiteUser.fromIdentity(ID, identity);
        if (identity.getPrincipal() instanceof JsonWebToken token) {
            for (String claim : List.of(HOSTED_DOMAIN, "given_name", "family_name", "locale")) {
                Object value = token.getClaim(claim);
                if (value != null) {
                    user = user.withAttribute(claim, value.toString());
                }
            }
        }
        return user;
    }

    @Override
    public Uni<OidcSuiteUser> enrich(OidcSuiteUser user, SecurityIdentity identity) {
        JsonWebToken token = (JsonWebToken) identity.getPrincipal();
        if (!issuers().contains(withoutTrailingSlash(String.valueOf(token.getIssuer())))) {
            return denied("The token was not issued by Google");
        }
        List<String> domains = config.hostedDomains().orElse(List.of());
        if (!domains.isEmpty() && !domains.contains(user.attributes().get(HOSTED_DOMAIN))) {
            return denied("The account does not belong to an allowed Google Workspace domain");
        }
        return Uni.createFrom().item(user);
    }

    private static Uni<OidcSuiteUser> denied(String reason) {
        return Uni.createFrom().failure(new LoginDeniedException(reason));
    }

    private static String withoutTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
