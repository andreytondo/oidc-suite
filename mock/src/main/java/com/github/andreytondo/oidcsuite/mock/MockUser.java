package com.github.andreytondo.oidcsuite.mock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A fictitious person the mock provider can sign in. {@code claims} carries provider-specific
 * extras such as {@code hd} (Google) or the gov.br reliability data.
 */
public record MockUser(String subject, String name, String email, String picture, Map<String, Object> claims,
        List<MockCompany> companies) {

    public MockUser {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(email, "email");
        claims = Map.copyOf(claims);
        companies = List.copyOf(companies);
    }

    public static MockUser of(String subject, String name, String email) {
        return new MockUser(subject, name, email, null, Map.of(), List.of());
    }

    public MockUser withClaim(String claim, Object value) {
        Map<String, Object> extended = new LinkedHashMap<>(claims);
        extended.put(claim, value);
        return new MockUser(subject, name, email, picture, extended, companies);
    }

    public MockUser withCompany(String cnpj, String companyName) {
        List<MockCompany> extended = new ArrayList<>(companies);
        extended.add(new MockCompany(cnpj, companyName));
        return new MockUser(subject, name, email, picture, claims, extended);
    }

    Map<String, Object> standardClaims() {
        Map<String, Object> standard = new LinkedHashMap<>();
        standard.put("sub", subject);
        standard.put("name", name);
        standard.put("email", email);
        if (picture != null) {
            standard.put("picture", picture);
        }
        standard.putAll(claims);
        return standard;
    }
}
