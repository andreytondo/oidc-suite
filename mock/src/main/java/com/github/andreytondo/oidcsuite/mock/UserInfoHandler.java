package com.github.andreytondo.oidcsuite.mock;

import io.vertx.core.Handler;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

final class UserInfoHandler implements Handler<RoutingContext> {

    private static final String BEARER_PREFIX = "Bearer ";

    private final IdpContext context;

    UserInfoHandler(IdpContext context) {
        this.context = context;
    }

    @Override
    public void handle(RoutingContext ctx) {
        String header = ctx.request().getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            unauthorized(ctx);
            return;
        }
        context.grants().userFor(header.substring(BEARER_PREFIX.length()))
                .ifPresentOrElse(
                        user -> Responses.json(ctx, 200, new JsonObject(context.config().profile().claimsFor(user))),
                        () -> unauthorized(ctx));
    }

    private static void unauthorized(RoutingContext ctx) {
        ctx.response().putHeader(Responses.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
        Responses.json(ctx, 401, new JsonObject().put("error", "invalid_token"));
    }
}
