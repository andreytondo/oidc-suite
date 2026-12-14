package com.github.andreytondo.oidcsuite.entra;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.logging.Logger;

import com.github.andreytondo.oidcsuite.core.LoginDeniedException;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.oidc.AccessTokenCredential;
import io.quarkus.oidc.OidcTenantConfigBuilder;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;

/**
 * Sign in with Microsoft Entra ID (v2.0 endpoint). Entra names the tenant in the issuer, so a multi-tenant
 * application cannot list its issuers up front: the issuer is checked here against the {@code tid} claim and
 * the tenants the application allows.
 */
@ApplicationScoped
public class EntraProvider implements OidcSuiteProvider {

    public static final String ID = "entra";

    private static final String AUTHORITY = "https://login.microsoftonline.com/";
    private static final Pattern ISSUER = Pattern.compile(
            "^" + Pattern.quote(AUTHORITY)
                    + "([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/v2\\.0/?$");
    private static final Pattern GUID = Pattern
            .compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    /** The tenant that issues every personal Microsoft account (Outlook, Xbox, Skype) its tokens. */
    static final String CONSUMERS_TENANT = "9188040d-6c67-4c5b-b112-36a304b66dad";

    private static final Logger LOG = Logger.getLogger(EntraProvider.class);

    private final EntraConfig config;
    private final GraphClient graph;
    private final ProviderConfig common;

    @Inject
    EntraProvider(EntraConfig config, OidcSuiteConfig suite, GraphClient graph) {
        this.graph = graph;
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
        return Optional.of(AUTHORITY + config.tenant() + "/v2.0");
    }

    @Override
    public List<String> defaultScopes() {
        List<String> scopes = new ArrayList<>(List.of("openid", "profile", "email"));
        if (config.offlineAccess()) {
            scopes.add("offline_access");
        }
        if (config.graph().resolveGroupOverage()) {
            scopes.add("User.Read");
        }
        return scopes;
    }

    @Override
    public Set<String> issuers() {
        return common.authServerUrl().map(Set::of).orElse(Set.of());
    }

    @Override
    public boolean acceptsIssuer(String issuer) {
        if (issuer == null) {
            return false;
        }
        if (OidcSuiteProvider.super.acceptsIssuer(issuer)) {
            return true;
        }
        Matcher matcher = ISSUER.matcher(issuer);
        return matcher.matches() && tenantAllowed(matcher.group(1));
    }

    @Override
    public void customize(OidcTenantConfigBuilder tenant) {
        tenant.token().issuer("any").end();
    }

    @Override
    public OidcSuiteUser toUser(SecurityIdentity identity) {
        OidcSuiteUser user = OidcSuiteUser.fromIdentity(ID, identity);
        if (!(identity.getPrincipal() instanceof JsonWebToken token)) {
            return user;
        }
        String username = claim(token, "preferred_username");
        if (user.email() == null && username != null && username.contains("@") && !username.contains("#EXT#")) {
            // A guest's user name is a mangled address of the host tenant, not a mailbox.
            user = new OidcSuiteUser(user.provider(), user.subject(), user.name(), username, false, user.picture(),
                    user.roles(), user.attributes());
        }
        for (String claim : List.of("tid", "oid", "preferred_username")) {
            String value = claim(token, claim);
            if (value != null) {
                user = user.withAttribute(claim, value);
            }
        }
        List<String> groups = list(token, "groups");
        if (!groups.isEmpty()) {
            user = user.withAttribute("groups", groups);
        }
        return user.withAttribute("account_type", accountType(token)).withRoles(list(token, "roles"));
    }

    /**
     * {@code personal} for a Microsoft account, {@code guest} for someone whose account lives in another
     * directory than the one that issued the token, and {@code organizational} otherwise.
     */
    private static String accountType(JsonWebToken token) {
        if (CONSUMERS_TENANT.equalsIgnoreCase(claim(token, "tid"))) {
            return "personal";
        }
        String idp = claim(token, "idp");
        return idp != null && !idp.equals(String.valueOf(token.getIssuer())) ? "guest" : "organizational";
    }

    @Override
    public Uni<OidcSuiteUser> enrich(OidcSuiteUser user, SecurityIdentity identity) {
        JsonWebToken token = (JsonWebToken) identity.getPrincipal();
        String issuer = String.valueOf(token.getIssuer());
        if (!acceptsIssuer(issuer)) {
            return denied("The token was not issued by Entra ID for an allowed tenant");
        }
        String tid = claim(token, "tid");
        Matcher matcher = ISSUER.matcher(issuer);
        if (matcher.matches() && (tid == null || !tid.equalsIgnoreCase(matcher.group(1)))) {
            return denied("The tenant of the token does not match its issuer");
        }
        if (tid != null && !tenantAllowed(tid)) {
            return denied("The account does not belong to an allowed Entra ID tenant");
        }
        return hasGroupOverage(token) ? withGraphGroups(user, identity) : Uni.createFrom().item(user);
    }

    /** The token carries no {@code groups} but says where to find them: the user is in too many to list. */
    private static boolean hasGroupOverage(JsonWebToken token) {
        return list(token, "groups").isEmpty() && token.getClaim("_claim_names") instanceof Map<?, ?> names
                && names.containsKey("groups");
    }

    private Uni<OidcSuiteUser> withGraphGroups(OidcSuiteUser user, SecurityIdentity identity) {
        OidcSuiteUser unresolved = user.withAttribute("groups_overage", true);
        AccessTokenCredential access = identity.getCredential(AccessTokenCredential.class);
        if (!config.graph().resolveGroupOverage() || access == null) {
            return Uni.createFrom().item(unresolved);
        }
        return graph.memberObjects(access.getToken()).map(groups -> user.withAttribute("groups", groups).withRoles(groups))
                .onFailure().recoverWithItem(failure -> {
                    LOG.warnf("Cannot list the groups of a user in group overage (%s); signing in without them",
                            failure.getMessage());
                    return unresolved;
                });
    }

    private boolean tenantAllowed(String tid) {
        List<String> allowed = config.allowedTenants().orElse(List.of());
        if (!allowed.isEmpty()) {
            return allowed.stream().anyMatch(tid::equalsIgnoreCase);
        }
        String tenant = config.tenant();
        boolean personal = CONSUMERS_TENANT.equalsIgnoreCase(tid);
        if (GUID.matcher(tenant).matches()) {
            return tenant.equalsIgnoreCase(tid);
        }
        return switch (tenant.toLowerCase(Locale.ROOT)) {
            case "consumers" -> personal;
            case "organizations" -> !personal;
            default -> true;
        };
    }

    private static Uni<OidcSuiteUser> denied(String reason) {
        return Uni.createFrom().failure(new LoginDeniedException(reason));
    }

    private static String claim(JsonWebToken token, String name) {
        Object value = token.getClaim(name);
        return value == null ? null : value.toString();
    }

    private static List<String> list(JsonWebToken token, String name) {
        Object value = token.getClaim(name);
        if (value instanceof Iterable<?> iterable) {
            return StreamSupport.stream(iterable.spliterator(), false)
                    .map(entry -> String.valueOf(entry).replaceAll("^\"|\"$", "")).toList();
        }
        return List.of();
    }
}
