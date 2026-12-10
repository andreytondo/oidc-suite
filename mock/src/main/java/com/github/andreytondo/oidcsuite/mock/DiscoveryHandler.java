package com.github.andreytondo.oidcsuite.mock;

import io.vertx.core.Handler;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

final class DiscoveryHandler implements Handler<RoutingContext> {

    private final IdpContext context;

    DiscoveryHandler(IdpContext context) {
        this.context = context;
    }

    @Override
    public void handle(RoutingContext ctx) {
        String issuer = context.issuer().get();
        Responses.json(ctx, 200, new JsonObject()
                .put("issuer", issuer)
                .put("authorization_endpoint", issuer + Paths.AUTHORIZE)
                .put("token_endpoint", issuer + Paths.TOKEN)
                .put("jwks_uri", issuer + Paths.JWKS)
                .put("userinfo_endpoint", issuer + Paths.USERINFO)
                .put("end_session_endpoint", issuer + Paths.LOGOUT)
                .put("response_types_supported", new JsonArray().add("code"))
                .put("subject_types_supported", new JsonArray().add("public"))
                .put("id_token_signing_alg_values_supported", new JsonArray().add("RS256"))
                .put("code_challenge_methods_supported", new JsonArray().add("S256"))
                .put("token_endpoint_auth_methods_supported",
                        new JsonArray().add("client_secret_basic").add("client_secret_post")));
    }
}
