package com.github.andreytondo.oidcsuite.mock;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Which real-world provider the mock imitates: its default users and the claims it adds to tokens. */
public enum MockProfile {

    GOOGLE {
        @Override
        List<MockUser> defaultUsers() {
            return List.of(
                    MockUser.of("110169484474386276334", "Maria Workspace", "maria@example.com")
                            .withClaim("hd", "example.com"),
                    MockUser.of("118201843092311234567", "João Pessoal", "joao@gmail.com"));
        }

        @Override
        Map<String, Object> extraClaims(MockUser user) {
            return Map.of("email_verified", true);
        }
    },

    GOVBR {
        @Override
        List<MockUser> defaultUsers() {
            return List.of(
                    MockUser.of("12345678909", "Maria Ouro", "maria.ouro@example.com")
                            .withClaim("phone_number", "+5561999990001"),
                    MockUser.of("52998224725", "João Bronze", "joao.bronze@example.com")
                            .withClaim("phone_number", "+5561999990002"));
        }

        @Override
        Map<String, Object> extraClaims(MockUser user) {
            return Map.of("email_verified", true, "amr", List.of("passwd"));
        }
    };

    abstract List<MockUser> defaultUsers();

    abstract Map<String, Object> extraClaims(MockUser user);

    Map<String, Object> claimsFor(MockUser user) {
        Map<String, Object> claims = new LinkedHashMap<>(user.standardClaims());
        claims.putAll(extraClaims(user));
        return claims;
    }
}
