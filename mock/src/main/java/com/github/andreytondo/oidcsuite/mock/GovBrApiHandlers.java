package com.github.andreytondo.oidcsuite.mock;

import io.vertx.core.http.HttpHeaders;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;

/** The gov.br services a citizen's access token opens: the photo and the companies. */
final class GovBrApiHandlers {

    /** A 1x1 PNG, base64 encoded the way gov.br returns pictures. */
    static final String PICTURE = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";

    private final IdpContext context;

    GovBrApiHandlers(IdpContext context) {
        this.context = context;
    }

    void picture(RoutingContext ctx) {
        Bearer.userOf(ctx, context.grants()).ifPresentOrElse(
                user -> ctx.response().putHeader(HttpHeaders.CONTENT_TYPE, "text/plain").end(PICTURE),
                () -> Bearer.reject(ctx));
    }

    void companies(RoutingContext ctx) {
        Bearer.userOf(ctx, context.grants()).ifPresentOrElse(user -> {
            JsonArray companies = new JsonArray();
            user.companies().forEach(company -> companies.add(new JsonObject()
                    .put("cnpj", company.cnpj())
                    .put("razaoSocial", company.name())
                    .put("dataCriacao", "2025-05-28T16:54:53.871-0300")));
            ctx.response().setStatusCode(200).putHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                    .end(companies.encode());
        }, () -> Bearer.reject(ctx));
    }
}
