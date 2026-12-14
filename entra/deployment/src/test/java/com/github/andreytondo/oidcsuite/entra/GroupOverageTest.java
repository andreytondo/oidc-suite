package com.github.andreytondo.oidcsuite.entra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

/** A user in too many groups for the token gets them from Graph, with the access token of the login. */
class GroupOverageTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.ENTRA);
    private static final String BIA = MOCK.users().get(4).subject();

    @RegisterExtension
    @Order(1)
    static final GraphServer GRAPH = new GraphServer();

    @RegisterExtension
    @Order(2)
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class, GraphServer.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "entra")
            .overrideConfigKey("quarkus.oidc-suite.providers.entra.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.entra.graph.url", "${" + GraphServer.URL_PROPERTY + "}");

    @Test
    void theGroupsComeFromGraph() {
        HttpResponse<String> response = new Browser().signIn("/me", BIA);

        assertEquals(200, response.statusCode());
        for (String group : GraphServer.GROUPS) {
            assertTrue(response.body().contains(group), response.body());
        }
        assertTrue(GraphServer.calls().stream().anyMatch(call -> call.startsWith("POST /v1.0/me/getMemberObjects Bearer ")),
                GraphServer.calls().toString());
    }

    @Test
    void usersWhoseTokenListsTheirGroupsDoNotCallGraph() {
        int before = GraphServer.calls().size();

        new Browser().signIn("/me", MOCK.users().get(0).subject());

        assertEquals(before, GraphServer.calls().size());
    }

    @Test
    void theLoginAsksForUserRead() {
        String location = Browser.locationOf(new Browser().get(Browser.APP + "/auth/entra/login")).toString();

        assertTrue(location.contains("User.Read"), location);
    }
}
