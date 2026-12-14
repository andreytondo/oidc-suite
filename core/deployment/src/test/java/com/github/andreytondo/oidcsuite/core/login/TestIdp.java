package com.github.andreytondo.oidcsuite.core.login;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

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
    private static final String SIGNER_PROPERTY = "test.idp.signer";
    private static final String CLAIMS_SIGNER_PROPERTY = "test.idp.claims-signer";
    public static final MockIdpConfig CONFIG = MockIdpConfig.defaults(MockProfile.GOVBR);
    public static final MockUser MARIA = CONFIG.users().get(0);
    public static final MockUser JOAO = CONFIG.users().get(1);

    private static final long TIMEOUT_SECONDS = 10;

    private final MockIdpConfig config;
    private Vertx vertx;
    private MockIdp idp;

    public TestIdp() {
        this(MockProfile.GOVBR);
    }

    public TestIdp(MockProfile profile) {
        this(MockIdpConfig.defaults(profile));
    }

    /** A provider whose tokens stay valid for {@code tokenLifetime}, to watch what happens when they expire. */
    public TestIdp(MockProfile profile, Duration tokenLifetime) {
        this(MockIdpConfig.defaults(profile).withTokenLifetime(tokenLifetime));
    }

    private TestIdp(MockIdpConfig config) {
        this.config = config;
    }

    /** The configuration of the running instance; unlike {@link #CONFIG} it follows the profile asked for. */
    public MockIdpConfig config() {
        return config;
    }

    /**
     * An ID token for {@code user} that names {@code issuer} as its issuer. The running provider is found
     * through a function in the system properties, because the test class sees other copies of this class and of
     * {@link MockIdp} than the ones JUnit started.
     */
    public String idToken(MockUser user, String issuer) {
        @SuppressWarnings("unchecked")
        BiFunction<String, String, String> signer = (BiFunction<String, String, String>) System.getProperties()
                .get(SIGNER_PROPERTY);
        return signer.apply(user.subject(), issuer);
    }

    /** Any claims, signed with the keys the running provider publishes. */
    @SuppressWarnings("unchecked")
    public String sign(java.util.Map<String, Object> claims) {
        return ((java.util.function.Function<java.util.Map<String, Object>, String>) System.getProperties()
                .get(CLAIMS_SIGNER_PROPERTY)).apply(claims);
    }

    public static String issuer() {
        return System.getProperty(ISSUER_PROPERTY);
    }

    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        vertx = Vertx.vertx();
        idp = MockIdp.start(vertx, config).toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        System.setProperty(ISSUER_PROPERTY, idp.issuer());
        System.getProperties().put(SIGNER_PROPERTY, (BiFunction<String, String, String>) this::signIdToken);
        System.getProperties().put(CLAIMS_SIGNER_PROPERTY,
                (java.util.function.Function<java.util.Map<String, Object>, String>) idp::sign);
    }

    private String signIdToken(String subject, String issuer) {
        MockUser user = config.users().stream().filter(candidate -> candidate.subject().equals(subject))
                .findFirst().orElseThrow();
        return idp.idToken(user, issuer);
    }

    @Override
    public void afterAll(ExtensionContext context) throws Exception {
        System.clearProperty(ISSUER_PROPERTY);
        System.getProperties().remove(SIGNER_PROPERTY);
        System.getProperties().remove(CLAIMS_SIGNER_PROPERTY);
        idp.stop().toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        vertx.close().toCompletionStage().toCompletableFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }
}
