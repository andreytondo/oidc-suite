package com.github.andreytondo.oidcsuite.mock;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.net.URLEncoder;

import io.vertx.core.Handler;
import io.vertx.ext.web.RoutingContext;

/** RP-initiated logout: there is no provider session to end, so it only honours the redirect. */
final class LogoutHandler implements Handler<RoutingContext> {

    @Override
    public void handle(RoutingContext ctx) {
        String redirectUri = ctx.request().getParam("post_logout_redirect_uri");
        if (redirectUri == null) {
            Responses.html(ctx, 200, "<!DOCTYPE html><html><body><p>Signed out.</p></body></html>");
            return;
        }
        String state = ctx.request().getParam("state");
        Responses.redirect(ctx, state == null
                ? redirectUri
                : redirectUri + (redirectUri.contains("?") ? '&' : '?') + "state=" + URLEncoder.encode(state, UTF_8));
    }
}
