package com.github.andreytondo.oidcsuite.core;

import java.security.Principal;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.eclipse.microprofile.jwt.JsonWebToken;

import io.quarkus.security.identity.SecurityIdentity;

/**
 * The signed-in person, normalized across providers. {@code attributes} holds what is specific to the
 * provider, such as the CPF of a gov.br citizen.
 */
public record OidcSuiteUser(
        String provider,
        String subject,
        String name,
        String email,
        boolean emailVerified,
        String picture,
        Set<String> roles,
        Map<String, Object> attributes) {

    /** Name of the {@link SecurityIdentity} attribute that carries the user. */
    public static final String IDENTITY_ATTRIBUTE = "oidc-suite.user";

    public OidcSuiteUser {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(subject, "subject");
        roles = Set.copyOf(roles);
        attributes = Map.copyOf(attributes);
    }

    /** Reads the standard OpenID Connect claims of the identity. */
    public static OidcSuiteUser fromIdentity(String provider, SecurityIdentity identity) {
        Set<String> roles = identity.getRoles();
        Principal principal = identity.getPrincipal();
        if (principal instanceof JsonWebToken token) {
            return new OidcSuiteUser(provider, token.getSubject(), stringClaim(token, "name"),
                    stringClaim(token, "email"), Boolean.TRUE.equals(token.getClaim("email_verified")),
                    stringClaim(token, "picture"), roles, Map.of());
        }
        return new OidcSuiteUser(provider, principal.getName(), null, null, false, null, roles, Map.of());
    }

    public static Optional<OidcSuiteUser> from(SecurityIdentity identity) {
        return Optional.ofNullable(identity.getAttribute(IDENTITY_ATTRIBUTE));
    }

    public OidcSuiteUser withRoles(Collection<String> additionalRoles) {
        Set<String> merged = new HashSet<>(roles);
        merged.addAll(additionalRoles);
        return new OidcSuiteUser(provider, subject, name, email, emailVerified, picture, merged, attributes);
    }

    public OidcSuiteUser withAttribute(String attribute, Object value) {
        Map<String, Object> merged = new HashMap<>(attributes);
        merged.put(attribute, value);
        return new OidcSuiteUser(provider, subject, name, email, emailVerified, picture, roles, merged);
    }

    private static String stringClaim(JsonWebToken token, String claim) {
        Object value = token.getClaim(claim);
        return value == null ? null : value.toString();
    }
}
