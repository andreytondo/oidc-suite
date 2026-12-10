package com.github.andreytondo.oidcsuite.mock;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Which real-world provider the mock imitates: its default users and the claims it adds to tokens. */
public enum MockProfile {

    GOOGLE {
        @Override
        boolean issuesRefreshTokens() {
            return true;
        }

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

    /** gov.br documents no refresh token: once the short-lived ID token expires, the user signs in again. */
    GOVBR {
        @Override
        boolean issuesRefreshTokens() {
            return false;
        }

        @Override
        List<MockUser> defaultUsers() {
            return List.of(
                    MockUser.of("12345678909", "Maria Ouro", "maria.ouro@example.com")
                            .withClaim("phone_number", "+5561999990001")
                            .withClaim("reliability_info", reliability("gold", "601", "626", "901"))
                            .withCompany("12345678000195", "Empresa Ouro Ltda"),
                    MockUser.of("52998224725", "João Bronze", "joao.bronze@example.com")
                            .withClaim("phone_number", "+5561999990002")
                            .withClaim("reliability_info", reliability("bronze", "101")));
        }

        @Override
        Map<String, Object> extraClaims(MockUser user) {
            return Map.of("email_verified", true, "amr", List.of("passwd"));
        }
    };

    private static Map<String, Object> reliability(String level, String... sealIds) {
        List<Map<String, Object>> seals = Arrays.stream(sealIds)
                .map(id -> Map.<String, Object> of("id", id, "updatedAt", "2025-07-02T14:17:16.001-0300"))
                .toList();
        return Map.of("level", level, "reliabilities", seals);
    }

    abstract boolean issuesRefreshTokens();

    abstract List<MockUser> defaultUsers();

    abstract Map<String, Object> extraClaims(MockUser user);

    Map<String, Object> claimsFor(MockUser user) {
        Map<String, Object> claims = new LinkedHashMap<>(user.standardClaims());
        claims.putAll(extraClaims(user));
        return claims;
    }
}
