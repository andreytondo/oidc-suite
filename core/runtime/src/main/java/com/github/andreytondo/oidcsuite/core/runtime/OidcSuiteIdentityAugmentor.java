package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.LoginDeniedException;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUserResolver;
import com.github.andreytondo.oidcsuite.core.event.LoginFailed;

import io.quarkus.arc.All;
import io.quarkus.oidc.runtime.OidcUtils;
import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;

/** Builds the {@link OidcSuiteUser} of identities that a suite provider authenticated. */
@ApplicationScoped
public class OidcSuiteIdentityAugmentor implements SecurityIdentityAugmentor {

    private final ProviderRegistry providers;
    private final List<OidcSuiteUserResolver> resolvers;
    private final OidcSuiteEvents events;
    private final UserCache cache;
    private final AppJwt appJwt;
    private final TokenRevocations revocations;

    @Inject
    OidcSuiteIdentityAugmentor(ProviderRegistry providers, @All List<OidcSuiteUserResolver> resolvers,
            OidcSuiteEvents events, UserCache cache, AppJwt appJwt, TokenRevocations revocations) {
        this.revocations = revocations;
        this.providers = providers;
        this.resolvers = resolvers;
        this.events = events;
        this.cache = cache;
        this.appJwt = appJwt;
    }

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (AppJwt.isAppTenant(identity.getAttribute(OidcUtils.TENANT_ID_ATTRIBUTE))) {
            return revocations.verify((JsonWebToken) identity.getPrincipal())
                    .replaceWith(() -> withUser(identity, appJwt.toUser(identity)));
        }
        return providerOf(identity)
                .map(provider -> augment(provider, identity, context))
                .orElseGet(() -> Uni.createFrom().item(identity));
    }

    private Optional<OidcSuiteProvider> providerOf(SecurityIdentity identity) {
        String tenantId = identity.getAttribute(OidcUtils.TENANT_ID_ATTRIBUTE);
        return tenantId == null ? Optional.empty() : providers.find(tenantId);
    }

    private Uni<SecurityIdentity> augment(OidcSuiteProvider provider, SecurityIdentity identity,
            AuthenticationRequestContext context) {
        OidcSuiteUser fromClaims = provider.toUser(identity);
        UserCache.Key key = new UserCache.Key(provider.id(), fromClaims.subject(), tokenId(identity));
        return cache.get(key)
                .chain(cached -> cached.map(user -> Uni.createFrom().item(withUser(identity, user)))
                        .orElseGet(() -> build(provider, fromClaims, identity, context, key)))
                .onFailure(LoginDeniedException.class).transform(denied -> deny(provider, denied));
    }

    private Uni<SecurityIdentity> build(OidcSuiteProvider provider, OidcSuiteUser fromClaims,
            SecurityIdentity identity, AuthenticationRequestContext context, UserCache.Key key) {
        return provider.enrich(fromClaims, identity)
                .chain(enriched -> context.runBlocking(() -> withUser(identity, resolve(enriched))))
                .chain(built -> cache.put(key, OidcSuiteUser.from(built).orElseThrow()).replaceWith(built));
    }

    private static String tokenId(SecurityIdentity identity) {
        if (identity.getPrincipal() instanceof JsonWebToken token) {
            return token.getTokenID() != null ? token.getTokenID() : token.getIssuedAtTime() + "/" + token.getExpirationTime();
        }
        return identity.getPrincipal().getName();
    }

    private OidcSuiteUser resolve(OidcSuiteUser user) {
        OidcSuiteUser resolved = user;
        for (OidcSuiteUserResolver resolver : resolvers) {
            resolved = resolver.resolve(resolved);
        }
        return resolved;
    }

    private static SecurityIdentity withUser(SecurityIdentity identity, OidcSuiteUser user) {
        return QuarkusSecurityIdentity.builder(identity)
                .addRoles(user.roles())
                .addAttribute(OidcSuiteUser.IDENTITY_ATTRIBUTE, user)
                .build();
    }

    private Throwable deny(OidcSuiteProvider provider, Throwable denied) {
        events.publish(new LoginFailed(provider.id(), denied.getMessage()));
        return new AuthenticationFailedException(denied.getMessage(), denied);
    }
}
