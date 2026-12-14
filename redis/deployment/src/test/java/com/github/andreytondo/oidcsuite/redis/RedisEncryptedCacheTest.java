package com.github.andreytondo.oidcsuite.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.core.login.ProtectedResource;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.test.QuarkusExtensionTest;

/** With a key configured, the user that reaches Redis is not readable there. */
class RedisEncryptedCacheTest {

    @RegisterExtension
    @Order(1)
    static final RedisServer REDIS = new RedisServer();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class, RedisServer.class))
            .overrideConfigKey("quarkus.redis.hosts", "${" + RedisServer.HOSTS_PROPERTY + "}")
            .overrideConfigKey("quarkus.redis.devservices.enabled", "false")
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "demo")
            .overrideConfigKey("quarkus.oidc-suite.providers.demo.scopes", "openid,email,profile")
            .overrideConfigKey("quarkus.oidc-suite.user-cache-encryption-keys",
                    "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=");

    @Inject
    RedisDataSource redis;

    @Test
    void theCachedUserIsEncryptedInRedis() {
        var user = MockIdpConfig.defaults(MockProfile.GOOGLE).users().get(0);

        assertEquals(200, new Browser().signIn("/protected", user.subject()).statusCode());

        List<String> keys = redis.key().keys("oidc-suite:user:demo:*");
        assertEquals(1, keys.size(), keys.toString());
        String stored = redis.value(String.class).get(keys.get(0));
        assertTrue(stored.startsWith("enc1:"), stored);
        assertFalse(stored.contains(user.email()), "the e-mail must not be readable in Redis");
    }
}
