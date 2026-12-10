package com.github.andreytondo.oidcsuite.core.runtime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.configuration.ConfigurationException;

class AppJwtKeysTest {

    @Test
    void productionWithoutAKeyIsRefused() {
        assertThrows(ConfigurationException.class,
                () -> AppJwt.requireKeyInProduction(LaunchMode.NORMAL, Optional.empty()));
    }

    @Test
    void productionWithAKeyIsAccepted() {
        assertDoesNotThrow(() -> AppJwt.requireKeyInProduction(LaunchMode.NORMAL, Optional.of("file:/key.pem")));
    }

    @Test
    void developmentAndTestsMayUseAGeneratedKey() {
        assertDoesNotThrow(() -> AppJwt.requireKeyInProduction(LaunchMode.DEVELOPMENT, Optional.empty()));
        assertDoesNotThrow(() -> AppJwt.requireKeyInProduction(LaunchMode.TEST, Optional.empty()));
    }
}
