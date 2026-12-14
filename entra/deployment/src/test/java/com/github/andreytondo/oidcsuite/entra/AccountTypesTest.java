package com.github.andreytondo.oidcsuite.entra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;
import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.test.QuarkusExtensionTest;

class AccountTypesTest {

    private static final MockIdpConfig MOCK = MockIdpConfig.defaults(MockProfile.ENTRA);
    private static final String ANA = MOCK.users().get(2).subject();
    private static final String CARLOS = MOCK.users().get(3).subject();

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "entra")
            .overrideConfigKey("quarkus.oidc-suite.providers.entra.enabled", "true");

    @Test
    void aPersonalAccountIsMarked() {
        HttpResponse<String> response = new Browser().signIn("/me", ANA);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("account_type=personal"), response.body());
        assertTrue(response.body().contains("email=ana@outlook.example"), response.body());
    }

    @Test
    void aGuestIsMarkedAndItsMangledUserNameIsNotTakenForAnEmail() {
        HttpResponse<String> response = new Browser().signIn("/me", CARLOS);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("account_type=guest"), response.body());
        assertTrue(response.body().contains("email=carlos@parceiro.example"), response.body());
    }

    @Test
    void anOrganizationalAccountIsMarked() {
        assertTrue(new Browser().signIn("/me", MOCK.users().get(0).subject()).body()
                .contains("account_type=organizational"));
    }
}
