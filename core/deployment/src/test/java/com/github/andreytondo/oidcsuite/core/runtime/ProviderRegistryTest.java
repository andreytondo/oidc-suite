package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;
import com.github.andreytondo.oidcsuite.core.TestProviderConfig;

import io.quarkus.runtime.configuration.ConfigurationException;

class ProviderRegistryTest {

    private static final TestProviderConfig COMPLETE = TestProviderConfig.complete("https://idp.example.com/");

    @Test
    void registersGenericProvidersById() {
        ProviderRegistry registry = new ProviderRegistry(List.of(), Map.of("keycloak", COMPLETE));

        assertEquals("keycloak", registry.find("keycloak").orElseThrow().id());
    }

    @Test
    void skipsDisabledProviders() {
        ProviderRegistry registry = new ProviderRegistry(List.of(), Map.of("off", COMPLETE.withEnabled(false)));

        assertTrue(registry.all().isEmpty());
    }

    @Test
    void rejectsTwoDedicatedProvidersWithTheSameId() {
        List<OidcSuiteProvider> dedicated = List.of(new DedicatedProvider("keycloak", COMPLETE),
                new DedicatedProvider("keycloak", COMPLETE));

        assertThrows(ConfigurationException.class, () -> new ProviderRegistry(dedicated, Map.of()));
    }

    @Test
    void aConfigurationEntryOfADedicatedProviderDoesNotCreateAGenericOne() {
        DedicatedProvider dedicated = new DedicatedProvider("keycloak", COMPLETE);

        ProviderRegistry registry = new ProviderRegistry(List.of(dedicated), Map.of("keycloak", COMPLETE));

        assertEquals(List.of(dedicated), List.copyOf(registry.all()));
    }

    @Test
    void rejectsAProviderWithoutClientId() {
        Map<String, ProviderConfig> generic = Map.of("keycloak", COMPLETE.withClientId(Optional.empty()));

        ConfigurationException failure = assertThrows(ConfigurationException.class,
                () -> new ProviderRegistry(List.of(), generic));
        assertTrue(failure.getMessage().contains("client-id"));
    }

    @Test
    void rejectsAProviderWithoutAuthServerUrl() {
        Map<String, ProviderConfig> generic = Map.of("keycloak", COMPLETE.withAuthServerUrl(Optional.empty()));

        ConfigurationException failure = assertThrows(ConfigurationException.class,
                () -> new ProviderRegistry(List.of(), generic));
        assertTrue(failure.getMessage().contains("auth-server-url"));
    }

    @Test
    void acceptsAProviderWhoseAuthServerUrlComesFromItsDefaults() {
        TestProviderConfig withoutUrl = COMPLETE.withAuthServerUrl(Optional.empty());
        DedicatedProvider provider = new DedicatedProvider("google", withoutUrl) {
            @Override
            public Optional<String> defaultAuthServerUrl() {
                return Optional.of("https://accounts.google.com");
            }
        };

        assertEquals("google", new ProviderRegistry(List.of(provider), Map.of()).find("google").orElseThrow().id());
    }

    @Test
    void findsByIssuerIgnoringTheTrailingSlash() {
        ProviderRegistry registry = new ProviderRegistry(List.of(), Map.of("keycloak", COMPLETE));

        assertEquals("keycloak", registry.findByIssuer("https://idp.example.com").orElseThrow().id());
        assertTrue(registry.findByIssuer("https://other.example.com").isEmpty());
    }

    private static class DedicatedProvider implements OidcSuiteProvider {

        private final String id;
        private final ProviderConfig config;

        DedicatedProvider(String id, ProviderConfig config) {
            this.id = id;
            this.config = config;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public ProviderConfig config() {
            return config;
        }
    }
}
