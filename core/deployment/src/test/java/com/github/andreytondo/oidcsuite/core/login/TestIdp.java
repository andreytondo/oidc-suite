package com.github.andreytondo.oidcsuite.core.login;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import com.github.andreytondo.oidcsuite.mock.MockIdp;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;
import com.github.andreytondo.oidcsuite.mock.MockUser;

import io.vertx.core.Vertx;

/**
 * Runs a mock identity provider around a test class. It must be registered before the application
 * starts; the application finds it through the {@value #ISSUER_PROPERTY} system property, so no state
 * lives in static initializers (the test class is loaded once by JUnit and once by Quarkus).
 */
public final class TestIdp implements BeforeAllCallback, AfterAllCallback {

    public static final String ISSUER_PROPERTY = "test.idp.issuer";
    public static final MockIdpConfig CONFIG = MockIdpConfig.defaults(MockProfile.GOVBR);
    public static final MockUser MARIA = CONFIG.users().get(0);
    public static final MockUser JOAO = CONFIG.users().get(1);

    private static final long TIMEOUT_SECONDS = 10;

    private Vertx vertx;
    private MockIdp idp;

    public static String issuer() {
        return System.getProperty(ISSUER_PROPERTY);
    }

    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        vertx = Vertx.vertx();
        idp = MockIdp.start(vertx, CONFIG).toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        System.setProperty(ISSUER_PROPERTY, idp.issuer());
    }

    @Override
    public void afterAll(ExtensionContext context) throws Exception {
        System.clearProperty(ISSUER_PROPERTY);
        idp.stop().toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        vertx.close().toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }
}
