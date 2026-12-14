package com.github.andreytondo.oidcsuite.entra;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

/**
 * A stand-in for Microsoft Graph that answers {@code POST /v1.0/me/getMemberObjects}. The address goes in a
 * system property, and what it saw in another, because the test class is loaded by JUnit and by Quarkus.
 */
public final class GraphServer implements BeforeAllCallback, AfterAllCallback {

    public static final String URL_PROPERTY = "test.graph.url";
    private static final String CALLS_PROPERTY = "test.graph.calls";
    public static final List<String> GROUPS = List.of("33333333-3333-3333-3333-333333333301",
            "33333333-3333-3333-3333-333333333302");

    private Vertx vertx;
    private HttpServer server;

    @Override
    @SuppressWarnings("unchecked")
    public void beforeAll(ExtensionContext context) throws Exception {
        List<String> authorizations = java.util.Collections.synchronizedList(new ArrayList<>());
        System.getProperties().put(CALLS_PROPERTY, authorizations);
        vertx = Vertx.vertx();
        server = vertx.createHttpServer().requestHandler(request -> {
            authorizations.add(request.method() + " " + request.path() + " " + request.getHeader("Authorization"));
            if (!"/v1.0/me/getMemberObjects".equals(request.path())
                    || request.getHeader("Authorization") == null) {
                request.response().setStatusCode(401).end();
                return;
            }
            request.response().putHeader("Content-Type", "application/json")
                    .end(new JsonObject().put("value", new JsonArray(GROUPS)).encode());
        }).listen(0).toCompletionStage().toCompletableFuture().get(5, TimeUnit.SECONDS);
        System.setProperty(URL_PROPERTY, "http://localhost:" + server.actualPort());
    }

    @SuppressWarnings("unchecked")
    public static List<String> calls() {
        return (List<String>) System.getProperties().get(CALLS_PROPERTY);
    }

    @Override
    public void afterAll(ExtensionContext context) throws Exception {
        System.clearProperty(URL_PROPERTY);
        System.getProperties().remove(CALLS_PROPERTY);
        server.close().toCompletionStage().toCompletableFuture().get(5, TimeUnit.SECONDS);
        vertx.close().toCompletionStage().toCompletableFuture().get(5, TimeUnit.SECONDS);
    }
}
