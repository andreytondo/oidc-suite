package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig.Endpoints;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig.RateLimit;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.event.LoggedOut;
import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.quarkus.oidc.runtime.OidcUtils;
import io.quarkus.runtime.LaunchMode;
import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.vertx.http.runtime.security.QuarkusHttpUser;
import io.quarkus.vertx.http.security.HttpSecurity;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.BodyHandler;

/** Serves the ready-made endpoints under the configured root path. */
@ApplicationScoped
public class OidcSuiteRoutes {

    private static final org.jboss.logging.Logger LOG = org.jboss.logging.Logger.getLogger(OidcSuiteRoutes.class);

    private static final int MAX_BODY_BYTES = 16 * 1024;

    private final OidcSuiteConfig config;
    private final ProviderRegistry providers;
    private final CodeExchange exchange;
    private final IdentityProviderManager identities;
    private final AppJwt appJwt;
    private final OidcSuiteStore store;
    private final TokenRevocations revocations;
    private final OidcSuiteEvents events;
    private final BackChannelLogout backChannelLogout;
    private final Observers observers;

    @Inject
    OidcSuiteRoutes(OidcSuiteConfig config, ProviderRegistry providers, CodeExchange exchange,
            IdentityProviderManager identities, AppJwt appJwt, OidcSuiteStore store, TokenRevocations revocations,
            OidcSuiteEvents events, BackChannelLogout backChannelLogout, Observers observers) {
        this.observers = observers;
        this.backChannelLogout = backChannelLogout;
        this.store = store;
        this.revocations = revocations;
        this.events = events;
        this.appJwt = appJwt;
        this.config = config;
        this.providers = providers;
        this.exchange = exchange;
        this.identities = identities;
    }

    void register(@Observes Router router) {
        String root = config.rootPath();
        Endpoints endpoints = config.endpoints();
        if (config.store().requireShared() && store instanceof InMemoryStore) {
            throw new io.quarkus.runtime.configuration.ConfigurationException(
                    "quarkus.oidc-suite.store.require-shared is on, but no OidcSuiteStore bean was declared, so the "
                            + "state would be kept in this instance's memory. Add quarkus-oidc-suite-redis or a bean "
                            + "of your own that implements OidcSuiteStore.");
        }
        if (appJwt.enabled() && store instanceof InMemoryStore && LaunchMode.current() == LaunchMode.NORMAL) {
            LOG.warn("Application tokens are on, but revocations are kept in this instance's memory: they are lost "
                    + "on restart and not seen by other instances. Declare a shared OidcSuiteStore (for example "
                    + "quarkus-oidc-suite-redis) if tokens must stay revoked.");
        }
        if (endpoints.providers().enabled()) {
            router.get(root + "/providers").handler(this::listProviders);
        }
        if (endpoints.login().enabled()) {
            RedirectPolicy policy = new RedirectPolicy(config.allowedRedirectOrigins().orElse(List.of()),
                    config.postLoginRedirect());
            router.get(root + "/:provider/login").handler(context -> login(context, policy));
        }
        RateLimiter limiter = rateLimiter(endpoints.token().rateLimit()).orElse(null);
        if (endpoints.token().enabled()) {
            token(router, root + "/:provider/token", limiter,
                    new TokenHandler(root, providers, exchange, identities, appJwt, false,
                            endpoints.token().requireNonce(), observers, events));
        }
        if (endpoints.refresh().enabled()) {
            token(router, root + "/:provider/refresh", limiter,
                    new TokenHandler(root, providers, exchange, identities, appJwt, true, false, observers, events));
        }
        if (endpoints.me().enabled()) {
            router.get(root + "/me").handler(this::me);
        }
        if (appJwt.enabled() && endpoints.jwks().enabled()) {
            router.get(root + "/.well-known/jwks.json").handler(this::jwks);
        }
        if (appJwt.enabled() && endpoints.logout().enabled()) {
            router.post(root + "/logout").handler(this::logout);
        }
        if (appJwt.enabled() && endpoints.backchannelLogout().enabled()) {
            var logoutLimit = endpoints.backchannelLogout().rateLimit();
            if (logoutLimit.enabled()) {
                RateLimiter logoutLimiter = new RateLimiter(store, logoutLimit.requests(), logoutLimit.window(),
                        "backchannel");
                router.post(root + "/:provider/backchannel-logout").order(-1).handler(rateLimited(logoutLimiter));
            }
            router.post(root + "/:provider/backchannel-logout")
                    .handler(BodyHandler.create(false).setBodyLimit(MAX_BODY_BYTES))
                    .handler(this::backchannelLogout);
        }
    }

    private void token(Router router, String path, RateLimiter limiter, Handler<RoutingContext> handler) {
        if (limiter != null) {
            router.post(path).order(-1).handler(rateLimited(limiter));
        }
        router.post(path).handler(BodyHandler.create(false).setBodyLimit(MAX_BODY_BYTES)).handler(handler);
    }

    private Optional<RateLimiter> rateLimiter(RateLimit limit) {
        return limit.enabled()
                ? Optional.of(new RateLimiter(store, limit.requests(), limit.window()))
                : Optional.empty();
    }

    private Handler<RoutingContext> rateLimited(RateLimiter limiter) {
        return context -> {
            // The body handler comes next; keep the request from delivering data while the store answers.
            context.request().pause();
            limiter.check(context.request().remoteAddress().host()).subscribe().with(verdict -> {
                context.request().resume();
                if (verdict.allowed()) {
                    context.next();
                    return;
                }
                observers.rateLimited();
                context.response().putHeader(HttpHeaders.RETRY_AFTER,
                        String.valueOf(verdict.retryAfter().toSeconds() + 1));
                Problems.send(context, 429, "Too many requests");
            }, context::fail);
        };
    }

    void secure(@Observes HttpSecurity http) {
        if (config.endpoints().login().enabled()) {
            http.path(config.rootPath() + "/*/login").authenticated();
        }
    }

    private void listProviders(RoutingContext context) {
        JsonArray list = new JsonArray();
        providers.all().forEach(provider -> list.add(new JsonObject()
                .put("id", provider.id())
                .put("loginUrl", config.rootPath() + "/" + provider.id() + "/login")));
        context.response().putHeader(HttpHeaders.CONTENT_TYPE, "application/json").end(list.encode());
    }

    private void login(RoutingContext context, RedirectPolicy policy) {
        String id = context.pathParam("provider");
        if (providers.find(id).isEmpty()) {
            Problems.send(context, 404, "Unknown provider");
            return;
        }
        context.redirect(policy.resolve(context.queryParams().get("redirect")));
    }

    private void backchannelLogout(RoutingContext context) {
        OidcSuiteProvider provider = providers.find(context.pathParam("provider")).orElse(null);
        if (provider == null) {
            Problems.send(context, 404, "Unknown provider");
            return;
        }
        String token = context.request().getFormAttribute("logout_token");
        if (token == null) {
            Problems.send(context, 400, "A logout_token is required");
            return;
        }
        backChannelLogout.handle(provider, token).subscribe().with(ignored -> context.response().setStatusCode(200)
                .putHeader(HttpHeaders.CACHE_CONTROL, "no-store").end(), failure -> {
                    if (failure instanceof BackChannelLogout.InvalidLogoutTokenException) {
                        LOG.debugf("Refused a logout token for %s: %s", provider.id(), failure.getMessage());
                        Problems.send(context, 400, "Invalid logout token");
                    } else if (failure instanceof CodeExchange.ExchangeFailedException) {
                        Problems.send(context, 502, "The identity provider is unavailable");
                    } else {
                        context.fail(failure);
                    }
                });
    }

    private void jwks(RoutingContext context) {
        context.response().putHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                .putHeader(HttpHeaders.CACHE_CONTROL, "public, max-age=300").end(appJwt.jwks().encode());
    }

    private void logout(RoutingContext context) {
        QuarkusHttpUser.getSecurityIdentity(context, identities).subscribe().with(identity -> {
            OidcSuiteUser user = OidcSuiteUser.from(identity).orElse(null);
            if (user == null || !AppJwt.isAppTenant(identity.getAttribute(OidcUtils.TENANT_ID_ATTRIBUTE))) {
                Problems.send(context, 401, "Not signed in");
                return;
            }
            boolean everywhere = "true".equals(context.queryParams().get("all"));
            Uni<Void> revoked = everywhere ? revocations.revokeAll(user.provider(), user.subject())
                    : revocations.revoke((JsonWebToken) identity.getPrincipal());
            revoked.subscribe().with(ignored -> {
                events.publish(new LoggedOut(user.provider()));
                context.response().setStatusCode(204).putHeader(HttpHeaders.CACHE_CONTROL, "no-store").end();
            }, context::fail);
        }, context::fail);
    }

    private void me(RoutingContext context) {
        QuarkusHttpUser.getSecurityIdentity(context, identities).subscribe().with(identity -> {
            OidcSuiteUser user = OidcSuiteUser.from(identity).orElse(null);
            if (user == null) {
                Problems.send(context, 401, "Not signed in");
                return;
            }
            context.response().putHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                    .putHeader(HttpHeaders.CACHE_CONTROL, "no-store").end(UserJson.of(user).encode());
        }, context::fail);
    }
}
