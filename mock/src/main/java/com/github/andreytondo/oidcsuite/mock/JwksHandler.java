package com.github.andreytondo.oidcsuite.mock;

import io.vertx.core.Handler;
import io.vertx.ext.web.RoutingContext;

final class JwksHandler implements Handler<RoutingContext> {

    private final IdpContext context;

    JwksHandler(IdpContext context) {
        this.context = context;
    }

    @Override
    public void handle(RoutingContext ctx) {
        Responses.json(ctx, 200, context.tokens().jwks());
    }
}
