package com.github.andreytondo.oidcsuite.mock;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.handler.BodyHandler;

/**
 * An in-memory OpenID Connect provider for development and tests. It supports the authorization code
 * flow with mandatory PKCE (S256) and accepts any {@code redirect_uri}, since it must never be exposed
 * outside a developer machine.
 */
public final class MockIdp {

    private static final String HOST = "127.0.0.1";

    private final HttpServer server;
    private final IdpContext context;

    private MockIdp(HttpServer server, IdpContext context) {
        this.server = server;
        this.context = context;
    }

    public static Future<MockIdp> start(Vertx vertx, MockIdpConfig config) {
        HttpServer server = vertx.createHttpServer();
        IdpContext context = new IdpContext(config, new TokenIssuer(), new GrantStore(),
                () -> "http://" + HOST + ":" + server.actualPort());
        server.requestHandler(router(vertx, context));
        return server.listen(0, HOST).map(listening -> new MockIdp(listening, context));
    }

    public String issuer() {
        return "http://" + HOST + ":" + port();
    }

    /**
     * Signs an ID token for {@code user} as this provider would, but with another {@code iss}. It imitates
     * credentials a front end obtained elsewhere, such as Google Identity Services, which may name the issuer
     * differently from the discovery document.
     */
    public String idToken(MockUser user, String issuer) {
        Map<String, Object> claims = new LinkedHashMap<>(context.config().profile().claimsFor(user));
        claims.put("iss", issuer);
        claims.put("aud", context.config().clientId());
        return context.tokens().sign(claims, Duration.ofHours(1));
    }

    /** Signs {@code claims} with the keys this provider publishes, for tests that need a token of a kind it never issues. */
    public String sign(Map<String, Object> claims) {
        return context.tokens().sign(claims, Duration.ofHours(1));
    }

    public int port() {
        return server.actualPort();
    }

    public Future<Void> stop() {
        return server.close();
    }

    private static Router router(Vertx vertx, IdpContext context) {
        AuthorizeHandler authorize = new AuthorizeHandler(context);
        Router router = Router.router(vertx);
        router.route().handler(BodyHandler.create());
        router.get(Paths.DISCOVERY).handler(new DiscoveryHandler(context));
        router.get(Paths.AUTHORIZE).handler(authorize::renderLogin);
        router.post(Paths.AUTHORIZE).handler(authorize::issueCode);
        router.post(Paths.TOKEN).handler(new TokenHandler(context));
        router.get(Paths.JWKS).handler(new JwksHandler(context));
        router.get(Paths.USERINFO).handler(new UserInfoHandler(context));
        router.route(Paths.LOGOUT).handler(new LogoutHandler());
        if (context.config().profile() == MockProfile.GOVBR) {
            GovBrApiHandlers govBr = new GovBrApiHandlers(context);
            router.get(Paths.PICTURE).handler(govBr::picture);
            router.get(Paths.COMPANIES).handler(govBr::companies);
        }
        return router;
    }
}
