package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.arc.All;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.runtime.configuration.ConfigurationException;

/** Every enabled provider of the application, validated at startup. */
@ApplicationScoped
public class ProviderRegistry {

    private final Map<String, OidcSuiteProvider> providers = new LinkedHashMap<>();

    @Inject
    ProviderRegistry(@All List<OidcSuiteProvider> dedicated, OidcSuiteConfig config) {
        this(dedicated, config.providers());
    }

    ProviderRegistry(List<OidcSuiteProvider> dedicated, Map<String, ProviderConfig> generic) {
        Set<String> claimed = dedicated.stream().map(OidcSuiteProvider::id).collect(Collectors.toSet());
        dedicated.forEach(this::register);
        generic.forEach((id, config) -> {
            if (!claimed.contains(id)) {
                register(new GenericOidcProvider(id, config));
            }
        });
    }

    void validateOnStartup(@Observes StartupEvent event) {
        // Creating the bean is what runs the validation.
    }

    public Optional<OidcSuiteProvider> find(String id) {
        return Optional.ofNullable(providers.get(id));
    }

    public Optional<OidcSuiteProvider> findByIssuer(String issuer) {
        String wanted = withoutTrailingSlash(issuer);
        return providers.values().stream()
                .filter(provider -> provider.issuers().stream()
                        .anyMatch(candidate -> withoutTrailingSlash(candidate).equals(wanted)))
                .findFirst();
    }

    public Collection<OidcSuiteProvider> all() {
        return providers.values();
    }

    private void register(OidcSuiteProvider provider) {
        if (!provider.config().enabled()) {
            return;
        }
        requireComplete(provider);
        if (providers.putIfAbsent(provider.id(), provider) != null) {
            throw new ConfigurationException("More than one OIDC Suite provider has the id '" + provider.id() + "'");
        }
    }

    private static void requireComplete(OidcSuiteProvider provider) {
        ProviderConfig config = provider.config();
        if (config.clientId().isEmpty()) {
            throw new ConfigurationException("OIDC Suite provider '" + provider.id() + "' needs a client-id");
        }
        if (config.authServerUrl().or(provider::defaultAuthServerUrl).isEmpty()) {
            throw new ConfigurationException("OIDC Suite provider '" + provider.id() + "' needs an auth-server-url");
        }
    }

    private static String withoutTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
