package com.github.andreytondo.oidcsuite.core.runtime;

import io.vertx.core.http.HttpHeaders;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

/** Writes {@code application/problem+json} error responses (RFC 9457) without leaking internal details. */
final class Problems {

    private static final String CONTENT_TYPE = "application/problem+json";

    private Problems() {
    }

    static void send(RoutingContext context, int status, String title) {
        JsonObject problem = new JsonObject().put("type", "about:blank").put("title", title).put("status", status);
        context.response()
                .setStatusCode(status)
                .putHeader(HttpHeaders.CONTENT_TYPE, CONTENT_TYPE)
                .end(problem.encode());
    }
}
