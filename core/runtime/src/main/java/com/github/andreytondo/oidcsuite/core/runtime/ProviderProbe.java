package com.github.andreytondo.oidcsuite.core.runtime;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;

import io.smallrye.mutiny.Uni;

/** Asks a provider whether it answers, for health checks. */
@ApplicationScoped
public class ProviderProbe {

    private final CodeExchange exchange;

    @Inject
    ProviderProbe(CodeExchange exchange) {
        this.exchange = exchange;
    }

    /**
     * Fetches the provider's discovery document now, whatever is remembered of it. Completes with
     * {@code true} when it answered and {@code false} when it did not, so it never fails.
     */
    public Uni<Boolean> reachable(OidcSuiteProvider provider) {
        return exchange.probe(provider).replaceWith(true).onFailure().recoverWithItem(false);
    }
}
