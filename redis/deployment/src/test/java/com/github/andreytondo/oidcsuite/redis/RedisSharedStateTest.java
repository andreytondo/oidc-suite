package com.github.andreytondo.oidcsuite.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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

/** The suite's own state ends up in Redis, where another instance would find it. */
class RedisSharedStateTest {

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
            .overrideConfigKey("quarkus.oidc-suite.endpoints.token.rate-limit.requests", "2");

    @Inject
    RedisDataSource redis;

    @Test
    void theUserCacheIsKeptInRedis() {
        String subject = MockIdpConfig.defaults(MockProfile.GOOGLE).users().get(0).subject();

        HttpResponse<String> response = new Browser().signIn("/protected", subject);

        assertEquals(200, response.statusCode());
        List<String> keys = redis.key().keys("oidc-suite:user:demo:*");
        assertEquals(1, keys.size(), keys.toString());
        assertTrue(redis.key().ttl(keys.get(0)) > 0, "the entry must expire");
    }

    @Test
    void theRateLimitCountsInRedis() throws Exception {
        HttpClient http = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder(URI.create(Browser.APP + "/auth/demo/token"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build();

        assertEquals(400, http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(400, http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(429, http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());

        assertEquals(1, redis.key().keys("oidc-suite:rate:*").size());
    }
}
