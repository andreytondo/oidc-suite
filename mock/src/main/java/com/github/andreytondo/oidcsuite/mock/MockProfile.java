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

    /** Keycloak puts the roles of the realm and of the client in nested claims of the token. */
    KEYCLOAK {
        @Override
        boolean issuesRefreshTokens() {
            return true;
        }

        @Override
        List<MockUser> defaultUsers() {
            return List.of(
                    MockUser.of("5d2f6a52-8f38-4a5c-a0a3-1d2b7b1c0001", "Maria Admin", "maria@example.com")
                            .withClaim("preferred_username", "maria")
                            .withClaim("given_name", "Maria")
                            .withClaim("family_name", "Admin")
                            .withClaim("realm_access", Map.of("roles", List.of("admin", "user")))
                            .withClaim("resource_access", Map.of("mock-client", Map.of("roles", List.of("editor")))),
                    MockUser.of("5d2f6a52-8f38-4a5c-a0a3-1d2b7b1c0002", "João Comum", "joao@example.com")
                            .withClaim("preferred_username", "joao")
                            .withClaim("realm_access", Map.of("roles", List.of("user"))));
        }

        @Override
        Map<String, Object> extraClaims(MockUser user) {
            return Map.of("email_verified", true);
        }
    },

    /** Entra ID names the tenant in the issuer and the claims {@code tid}, {@code oid} and {@code roles}. */
    ENTRA {
        @Override
        boolean issuesRefreshTokens() {
            return true;
        }

        @Override
        List<MockUser> defaultUsers() {
            return List.of(
                    MockUser.of("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA-maria", "Maria Contoso", "maria@contoso.example")
                            .withClaim("tid", "11111111-1111-1111-1111-111111111111")
                            .withClaim("oid", "22222222-2222-2222-2222-222222222201")
                            .withClaim("preferred_username", "maria@contoso.example")
                            .withClaim("roles", List.of("Admin"))
                            .withClaim("groups", List.of("33333333-3333-3333-3333-333333333301")),
                    MockUser.of("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA-joao", "João Fabrikam", "joao@fabrikam.example")
                            .withClaim("tid", "44444444-4444-4444-4444-444444444444")
                            .withClaim("oid", "22222222-2222-2222-2222-222222222202")
                            .withClaim("preferred_username", "joao@fabrikam.example"),
                    // A personal Microsoft account: the fixed tenant id of consumer accounts.
                    MockUser.of("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA-ana", "Ana Pessoal", "ana@outlook.example")
                            .withClaim("tid", "9188040d-6c67-4c5b-b112-36a304b66dad")
                            .withClaim("oid", "00000000-0000-0000-4444-000000000003")
                            .withClaim("preferred_username", "ana@outlook.example"),
                    // A guest of the Contoso tenant: signed in at another tenant, so idp differs from iss.
                    MockUser.of("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA-carlos", "Carlos Convidado", "carlos@parceiro.example")
                            .withClaim("tid", "11111111-1111-1111-1111-111111111111")
                            .withClaim("oid", "22222222-2222-2222-2222-222222222204")
                            .withClaim("preferred_username", "carlos_parceiro.example#EXT#@contoso.example")
                            .withClaim("idp", "https://sts.windows.net/55555555-5555-5555-5555-555555555555/"),
                    // In so many groups that Entra leaves them out of the token and points to Graph instead.
                    MockUser.of("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA-bia", "Bia Muitos Grupos", "bia@contoso.example")
                            .withClaim("tid", "11111111-1111-1111-1111-111111111111")
                            .withClaim("oid", "22222222-2222-2222-2222-222222222205")
                            .withClaim("preferred_username", "bia@contoso.example")
                            .withClaim("_claim_names", Map.of("groups", "src1")));
        }

        @Override
        Map<String, Object> extraClaims(MockUser user) {
            return Map.of();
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
