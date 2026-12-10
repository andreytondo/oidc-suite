package com.github.andreytondo.oidcsuite.mock;

import io.vertx.core.Handler;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

final class UserInfoHandler implements Handler<RoutingContext> {

    private final IdpContext context;

    UserInfoHandler(IdpContext context) {
        this.context = context;
    }

    @Override
    public void handle(RoutingContext ctx) {
        Bearer.userOf(ctx, context.grants()).ifPresentOrElse(
                user -> Responses.json(ctx, 200, new JsonObject(context.config().profile().claimsFor(user))),
                () -> Bearer.reject(ctx));
    }
}
