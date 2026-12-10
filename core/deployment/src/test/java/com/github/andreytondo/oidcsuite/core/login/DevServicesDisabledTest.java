package com.github.andreytondo.oidcsuite.core.login;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkus.test.QuarkusExtensionTest;

class DevServicesDisabledTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withEmptyApplication()
            .overrideConfigKey("quarkus.oidc-suite.dev-services.enabled", "false")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.scopes", "openid")
            .assertException(failure -> {
                StringBuilder causes = new StringBuilder();
                for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                    causes.append(cause.getMessage()).append('\n');
                }
                assertTrue(causes.toString().contains("needs a client-id"), causes.toString());
            });

    @Test
    void withoutDevServicesAnIncompleteProviderStillFails() {
        fail("The application must not start");
    }
}
