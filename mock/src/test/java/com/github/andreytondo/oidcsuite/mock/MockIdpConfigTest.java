package com.github.andreytondo.oidcsuite.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class MockIdpConfigTest {

    @Test
    void defaultsUseTheProfileUsers() {
        MockIdpConfig config = MockIdpConfig.defaults(MockProfile.GOOGLE);

        assertEquals(MockProfile.GOOGLE.defaultUsers(), config.users());
        assertEquals(MockIdpConfig.DEFAULT_CLIENT_ID, config.clientId());
    }

    @Test
    void requiresAtLeastOneUser() {
        MockIdpConfig defaults = MockIdpConfig.defaults(MockProfile.GOVBR);

        assertThrows(IllegalArgumentException.class, () -> defaults.withUsers(List.of()));
    }
}
