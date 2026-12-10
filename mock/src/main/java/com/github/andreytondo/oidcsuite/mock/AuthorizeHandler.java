package com.github.andreytondo.oidcsuite.mock;

import io.vertx.ext.web.RoutingContext;

/** Authorization endpoint: shows the user picker (GET) and issues the code for the chosen user (POST). */
final class AuthorizeHandler {

    private final IdpContext context;

    AuthorizeHandler(IdpContext context) {
        this.context = context;
    }

    void renderLogin(RoutingContext ctx) {
        try {
            AuthorizationRequest request = AuthorizationRequest.parse(ctx.request(), context.config());
            Responses.html(ctx, 200, AuthorizePages.login(request, context.config().users()));
        } catch (OAuthException e) {
            Responses.html(ctx, e.status(), AuthorizePages.error(e));
        }
    }

    void issueCode(RoutingContext ctx) {
        try {
            AuthorizationRequest request = AuthorizationRequest.parse(ctx.request(), context.config());
            MockUser user = context.config().findUser(ctx.request().getParam("user"))
                    .orElseThrow(() -> OAuthException.invalidRequest("Unknown user"));
            Responses.redirect(ctx, request.redirectUriWith(context.grants().issueCode(user, request)));
        } catch (OAuthException e) {
            Responses.html(ctx, e.status(), AuthorizePages.error(e));
        }
    }
}
