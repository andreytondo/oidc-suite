package com.github.andreytondo.oidcsuite.govbr;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.LoginDeniedException;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.oidc.OidcTenantConfigBuilder;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;
import io.vertx.core.json.DecodeException;
import io.vertx.core.json.JsonObject;

/**
 * Login com gov.br. The citizen's CPF is the subject, and the account level and seals come from the
 * {@code reliability_info} claim of the ID token.
 */
@ApplicationScoped
public class GovBrProvider implements OidcSuiteProvider {

    public static final String ID = "govbr";

    private static final String LEVEL_ATTRIBUTE = "level";

    private final GovBrConfig config;
    private final ProviderConfig common;

    @Inject
    GovBrProvider(GovBrConfig config, OidcSuiteConfig suite) {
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
        return Optional.of(config.environment().authServerUrl());
    }

    /** The base URL of gov.br's single sign-on, without a trailing slash. */
    public String authServerUrl() {
        String url = common.authServerUrl().orElseGet(config.environment()::authServerUrl);
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @Override
    public List<String> defaultScopes() {
        List<String> scopes = new ArrayList<>(
                List.of("openid", "email", "profile", "govbr_confiabilidades", "govbr_confiabilidades_idtoken"));
        if (config.companies().enabled()) {
            scopes.add("govbr_empresa");
        }
        return scopes;
    }

    @Override
    public Set<String> issuers() {
        String url = authServerUrl();
        return Set.of(url, url + "/");
    }

    @Override
    public void customize(OidcTenantConfigBuilder tenant) {
        tenant.authentication().nonceRequired(true).end();
        tenant.endSessionPath("/logout");
    }

    @Override
    public OidcSuiteUser toUser(SecurityIdentity identity) {
        JsonWebToken token = (JsonWebToken) identity.getPrincipal();
        String cpf = String.valueOf(token.getSubject()).replaceAll("\\D", "");
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("cpf", cpf);
        copyClaim(token, "social_name", attributes);
        copyClaim(token, "phone_number", attributes);
        copyClaim(token, "amr", attributes);
        Optional<GovBrLevel> level = reliability(token).map(info -> info.getString("level"))
                .flatMap(GovBrLevel::fromClaim);
        level.ifPresent(found -> attributes.put(LEVEL_ATTRIBUTE, found.name().toLowerCase()));
        attributes.put("seals", seals(token));
        return new OidcSuiteUser(ID, cpf, claim(token, "name"), claim(token, "email"),
                Boolean.parseBoolean(claim(token, "email_verified")), claim(token, "picture"),
                level.map(GovBrLevel::roles).orElse(Set.of()), attributes);
    }

    @Override
    public Uni<OidcSuiteUser> enrich(OidcSuiteUser user, SecurityIdentity identity) {
        Optional<GovBrLevel> minimum = config.minimumLevel();
        if (minimum.isEmpty() || user.roles().contains(minimum.get().role())) {
            return Uni.createFrom().item(user);
        }
        return Uni.createFrom().failure(new LoginDeniedException(
                "gov.br account level " + user.attributes().getOrDefault(LEVEL_ATTRIBUTE, "unknown")
                        + " is below the required " + minimum.get().name().toLowerCase()));
    }

    private static Optional<JsonObject> reliability(JsonWebToken token) {
        Object info = token.getClaim("reliability_info");
        if (info == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new JsonObject(info.toString()));
        } catch (DecodeException e) {
            return Optional.empty();
        }
    }

    private static List<String> seals(JsonWebToken token) {
        List<String> seals = new ArrayList<>();
        reliability(token).map(info -> info.getJsonArray("reliabilities")).ifPresent(array -> array.forEach(entry -> {
            if (entry instanceof JsonObject seal && seal.getString("id") != null) {
                seals.add(seal.getString("id"));
            }
        }));
        return List.copyOf(seals);
    }

    private static void copyClaim(JsonWebToken token, String claim, Map<String, Object> attributes) {
        Object value = token.getClaim(claim);
        if (value != null) {
            attributes.put(claim, value instanceof Iterable<?> iterable ? toList(iterable) : value.toString());
        }
    }

    private static List<String> toList(Iterable<?> values) {
        List<String> list = new ArrayList<>();
        values.forEach(value -> list.add(String.valueOf(value).replaceAll("^\"|\"$", "")));
        return list;
    }

    private static String claim(JsonWebToken token, String name) {
        Object value = token.getClaim(name);
        return value == null ? null : value.toString();
    }
}
