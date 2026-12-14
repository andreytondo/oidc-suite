package com.github.andreytondo.oidcsuite.observability;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.runtime.ProviderProbe;
import com.github.andreytondo.oidcsuite.core.runtime.ProviderRegistry;

import io.smallrye.health.api.AsyncHealthCheck;
import io.smallrye.health.api.HealthGroup;
import io.smallrye.mutiny.Uni;

/**
 * Whether each identity provider answers its discovery request. It is in its own group, served at
 * {@code /q/health/group/oidc-suite}, and deliberately not part of readiness: a provider that is down stops new
 * logins, but sessions and application tokens keep working, so taking the whole application out of rotation
 * would turn a partial outage into a total one.
 */
@HealthGroup("oidc-suite")
@ApplicationScoped
public class ProvidersHealthCheck implements AsyncHealthCheck {

    private record Report(HealthCheckResponse response, Instant at) {
    }

    private final ProviderRegistry providers;
    private final ProviderProbe probe;
    private final Duration ttl;
    private final Clock clock = Clock.systemUTC();
    private volatile Report last;

    @Inject
    ProvidersHealthCheck(ProviderRegistry providers, ProviderProbe probe, ObservabilityConfig config) {
        this.providers = providers;
        this.probe = probe;
        this.ttl = config.healthCacheTtl();
    }

    @Override
    public Uni<HealthCheckResponse> call() {
        Report known = last;
        if (known != null && known.at().plus(ttl).isAfter(clock.instant())) {
            return Uni.createFrom().item(known.response());
        }
        List<OidcSuiteProvider> all = new ArrayList<>(providers.all());
        if (all.isEmpty()) {
            return Uni.createFrom().item(HealthCheckResponse.up("oidc-suite providers"));
        }
        List<Uni<Boolean>> probes = all.stream().map(probe::reachable).toList();
        return Uni.combine().all().unis(probes).with(Boolean.class, answers -> {
            HealthCheckResponseBuilder builder = HealthCheckResponse.builder().name("oidc-suite providers");
            boolean allUp = true;
            for (int i = 0; i < all.size(); i++) {
                boolean up = answers.get(i);
                allUp &= up;
                builder.withData(all.get(i).id(), up ? "UP" : "DOWN");
            }
            HealthCheckResponse response = builder.status(allUp).build();
            last = new Report(response, clock.instant());
            return response;
        });
    }
}
