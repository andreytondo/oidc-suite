package com.github.andreytondo.oidcsuite.observability;

import java.time.Duration;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteObserver;
import com.github.andreytondo.oidcsuite.core.event.LoggedOut;
import com.github.andreytondo.oidcsuite.core.event.LoginFailed;
import com.github.andreytondo.oidcsuite.core.event.LoginSucceeded;
import com.github.andreytondo.oidcsuite.core.event.TokensRefreshed;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * The suite's metrics. Tags are the provider id and a short outcome, never free text, so the number of
 * series stays small.
 * <ul>
 * <li>{@code oidc.suite.login} (provider, outcome=success|failure): completed and refused logins
 * <li>{@code oidc.suite.logout} (provider) and {@code oidc.suite.token.refresh} (provider)
 * <li>{@code oidc.suite.token.requests} (provider, outcome=success|rejected|unavailable): the token and refresh
 * endpoints
 * <li>{@code oidc.suite.user.cache} (result=hit|miss)
 * <li>{@code oidc.suite.rate.limited}: requests turned away by the rate limit
 * <li>{@code oidc.suite.provider.calls} (provider, operation, outcome=success|failure): a timer of the calls to
 * the identity provider
 * </ul>
 */
@ApplicationScoped
public class OidcSuiteMetrics implements OidcSuiteObserver {

    private final MeterRegistry registry;

    @Inject
    OidcSuiteMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    void onLogin(@Observes LoginSucceeded event) {
        registry.counter("oidc.suite.login", "provider", event.user().provider(), "outcome", "success").increment();
    }

    void onLoginFailed(@Observes LoginFailed event) {
        registry.counter("oidc.suite.login", "provider", event.provider(), "outcome", "failure").increment();
    }

    void onLogout(@Observes LoggedOut event) {
        registry.counter("oidc.suite.logout", "provider", event.provider()).increment();
    }

    void onRefresh(@Observes TokensRefreshed event) {
        registry.counter("oidc.suite.token.refresh", "provider", event.provider()).increment();
    }

    @Override
    public void userCacheLookup(boolean hit) {
        registry.counter("oidc.suite.user.cache", "result", hit ? "hit" : "miss").increment();
    }

    @Override
    public void rateLimited() {
        registry.counter("oidc.suite.rate.limited").increment();
    }

    @Override
    public void providerCall(String provider, String operation, Duration duration, boolean success) {
        Timer.builder("oidc.suite.provider.calls").description("Calls from the suite to the identity provider")
                .tags("provider", provider, "operation", operation, "outcome", success ? "success" : "failure")
                .register(registry).record(duration);
    }

    @Override
    public void tokenRequest(String provider, String outcome) {
        registry.counter("oidc.suite.token.requests", "provider", provider, "outcome", outcome).increment();
    }
}
