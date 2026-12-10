package com.github.andreytondo.oidcsuite.core.deployment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.github.andreytondo.oidcsuite.core.OidcSuiteBuildTimeConfig;

import io.quarkus.deployment.IsDevServicesSupportedByLaunchMode;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.DevServicesResultBuildItem;
import io.quarkus.deployment.dev.devservices.DevServicesConfig;

/**
 * Starts a fake identity provider for every provider that is declared without a {@code client-id} or an
 * {@code auth-server-url}, and points the provider at it.
 */
class DevServicesProcessor {

    private static final String FEATURE = "oidc-suite";

    @BuildStep(onlyIf = IsDevServicesSupportedByLaunchMode.class)
    List<DevServicesResultBuildItem> mockProviders(OidcSuiteBuildTimeConfig config, DevServicesConfig devServices,
            List<DevProviderBuildItem> dedicated) {
        List<DevServicesResultBuildItem> services = new ArrayList<>();
        if (!config.devServices().enabled() || !devServices.enabled()) {
            return services;
        }
        for (ConfiguredProviders.Provider provider : ConfiguredProviders.read(dedicated).values()) {
            if (provider.needsDevService()) {
                services.add(service(provider));
            }
        }
        return services;
    }

    private static DevServicesResultBuildItem service(ConfiguredProviders.Provider provider) {
        return DevServicesResultBuildItem.<MockIdpService> owned()
                .feature(FEATURE)
                .name("oidc-suite-mock-" + provider.id())
                .description("Fake identity provider for '" + provider.id() + "'")
                .serviceName("oidc-suite-mock-" + provider.id())
                .startable(() -> new MockIdpService(provider))
                .configProvider(mock -> Map.of(
                        provider.property("auth-server-url"), mock.issuer(),
                        provider.property("client-id"), mock.config().clientId(),
                        provider.property("client-secret"), mock.config().clientSecret()))
                .build();
    }
}
