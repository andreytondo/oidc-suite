package com.github.andreytondo.oidcsuite.mock;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory registry of authorization codes (single use) and the access tokens handed out. */
final class GrantStore {

    static final Duration CODE_LIFETIME = Duration.ofSeconds(60);

    private static final int TOKEN_BYTES = 32;

    private final SecureRandom random = new SecureRandom();
    private final Map<String, AuthorizationGrant> codes = new ConcurrentHashMap<>();
    private final Map<String, MockUser> accessTokens = new ConcurrentHashMap<>();
    private final Map<String, RefreshGrant> refreshTokens = new ConcurrentHashMap<>();

    String issueCode(MockUser user, AuthorizationRequest request) {
        String code = randomToken();
        codes.put(code, new AuthorizationGrant(user, request, Instant.now().plus(CODE_LIFETIME)));
        return code;
    }

    Optional<AuthorizationGrant> redeem(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(codes.remove(code)).filter(grant -> grant.isValidAt(Instant.now()));
    }

    void rememberAccessToken(String accessToken, MockUser user) {
        accessTokens.put(accessToken, user);
    }

    Optional<MockUser> userFor(String accessToken) {
        return Optional.ofNullable(accessTokens.get(accessToken));
    }

    String issueRefreshToken(MockUser user, String scope) {
        String token = randomToken();
        refreshTokens.put(token, new RefreshGrant(user, scope));
        return token;
    }

    Optional<RefreshGrant> findRefreshGrant(String refreshToken) {
        return Optional.ofNullable(refreshToken).map(refreshTokens::get);
    }

    private String randomToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
