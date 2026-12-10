package com.github.andreytondo.oidcsuite.govbr;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;

import io.quarkus.test.QuarkusExtensionTest;

class MinimumLevelTest {

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "govbr")
            .overrideConfigKey("quarkus.oidc-suite.providers.govbr.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.govbr.minimum-level", "silver");

    @Test
    void accountsBelowTheMinimumLevelAreRefused() {
        assertEquals(401, new Browser().signIn("/citizen", "52998224725").statusCode());
    }

    @Test
    void accountsAtOrAboveTheMinimumLevelSignIn() {
        assertEquals(200, new Browser().signIn("/citizen", "12345678909").statusCode());
    }
}
