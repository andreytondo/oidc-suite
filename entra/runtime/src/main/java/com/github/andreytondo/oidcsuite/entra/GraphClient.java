package com.github.andreytondo.oidcsuite.entra;

import java.util.List;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.smallrye.mutiny.Uni;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.WebClient;

/** Asks Microsoft Graph about the signed-in user, with the access token the login obtained. */
@ApplicationScoped
public class GraphClient {

    private final WebClient client;
    private final EntraConfig.Graph config;

    @Inject
    GraphClient(Vertx vertx, EntraConfig config) {
        this.client = WebClient.create(vertx);
        this.config = config.graph();
    }

    @PreDestroy
    void close() {
        client.close();
    }

    /** The ids of every group and directory role the user belongs to, nested ones included. */
    Uni<List<String>> memberObjects(String accessToken) {
        String base = config.url().endsWith("/") ? config.url().substring(0, config.url().length() - 1) : config.url();
        return Uni.createFrom().completionStage(() -> client.postAbs(base + "/v1.0/me/getMemberObjects")
                .timeout(config.timeout().toMillis()).bearerTokenAuthentication(accessToken)
                .sendJsonObject(new JsonObject().put("securityEnabledOnly", false)).toCompletionStage())
                .map(response -> {
                    if (response.statusCode() != 200) {
                        throw new IllegalStateException("Graph answered " + response.statusCode());
                    }
                    JsonArray ids = response.bodyAsJsonObject().getJsonArray("value", new JsonArray());
                    return ids.stream().map(String::valueOf).toList();
                });
    }
}
