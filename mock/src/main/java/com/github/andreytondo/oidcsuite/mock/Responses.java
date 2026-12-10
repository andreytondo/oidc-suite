package com.github.andreytondo.oidcsuite.mock;

import io.vertx.core.http.HttpHeaders;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

final class Responses {

    static final String WWW_AUTHENTICATE = "WWW-Authenticate";

    private Responses() {
    }

    static void json(RoutingContext ctx, int status, JsonObject body) {
        ctx.response()
                .setStatusCode(status)
                .putHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                .putHeader(HttpHeaders.CACHE_CONTROL, "no-store")
                .end(body.encode());
    }

    static void html(RoutingContext ctx, int status, String body) {
        ctx.response()
                .setStatusCode(status)
                .putHeader(HttpHeaders.CONTENT_TYPE, "text/html; charset=utf-8")
                .end(body);
    }

    static void redirect(RoutingContext ctx, String location) {
        ctx.response()
                .setStatusCode(302)
                .putHeader(HttpHeaders.LOCATION, location)
                .end();
    }

    static void oauthError(RoutingContext ctx, OAuthException error) {
        if (error.status() == 401) {
            ctx.response().putHeader(WWW_AUTHENTICATE, "Basic realm=\"mock-idp\"");
        }
        json(ctx, error.status(), new JsonObject()
                .put("error", error.error())
                .put("error_description", error.getMessage()));
    }
}
