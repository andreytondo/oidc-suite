package com.github.andreytondo.oidcsuite.govbr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.andreytondo.oidcsuite.core.login.Browser;

import io.quarkus.test.QuarkusExtensionTest;

class GovBrLoginTest {

    private static final String MARIA = "12345678909";
    private static final String JOAO = "52998224725";

    @RegisterExtension
    static final QuarkusExtensionTest TEST = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(ProtectedResource.class, Browser.class))
            .overrideConfigKey("quarkus.oidc-suite.default-provider", "govbr")
            .overrideConfigKey("quarkus.oidc-suite.providers.govbr.enabled", "true")
            .overrideConfigKey("quarkus.oidc-suite.govbr.companies.enabled", "true");

    @Test
    void citizenIsIdentifiedByCpfWithLevelAndSeals() {
        HttpResponse<String> response = new Browser().signIn("/citizen", MARIA);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("cpf=" + MARIA), response.body());
        assertTrue(response.body().contains("name=Maria Ouro"), response.body());
        assertTrue(response.body().contains("level=gold"), response.body());
        assertTrue(response.body().contains("seals=[601, 626, 901]"), response.body());
    }

    @Test
    void higherLevelsIncludeTheLowerOnes() {
        HttpResponse<String> response = new Browser().signIn("/citizen", MARIA);

        assertTrue(response.body().contains("roles=[govbr:nivel:bronze, govbr:nivel:ouro, govbr:nivel:prata]"),
                response.body());
    }

    @Test
    void photoIsFetchedWithTheCitizensAccessToken() {
        HttpResponse<String> response = new Browser().signIn("/citizen/photo", MARIA);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().startsWith("photo bytes="), response.body());
    }

    @Test
    void companiesAreFetchedWhenTheScopeIsRequested() {
        HttpResponse<String> response = new Browser().signIn("/citizen/companies", MARIA);

        assertEquals(200, response.statusCode());
        assertEquals("[12345678000195:Empresa Ouro Ltda]", response.body());
    }

    @Test
    void goldAreaAdmitsGoldAccountsOnly() {
        assertEquals(200, new Browser().signIn("/citizen/gold", MARIA).statusCode());
        assertEquals(403, new Browser().signIn("/citizen/gold", JOAO).statusCode());
    }
}
