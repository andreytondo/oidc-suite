package com.github.andreytondo.oidcsuite.mock;

import java.util.Optional;

import io.vertx.core.http.HttpHeaders;
import io.vertx.ext.web.RoutingContext;

/** Finds the user a bearer access token was issued to. */
final class Bearer {

    private static final String PREFIX = "Bearer ";

    private Bearer() {
    }

    static Optional<MockUser> userOf(RoutingContext ctx, GrantStore grants) {
        String header = ctx.request().getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(PREFIX)) {
            return Optional.empty();
        }
        return grants.userFor(header.substring(PREFIX.length()));
    }

    static void reject(RoutingContext ctx) {
        ctx.response().putHeader(Responses.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
        Responses.json(ctx, 401, new io.vertx.core.json.JsonObject().put("error", "invalid_token"));
    }
}
