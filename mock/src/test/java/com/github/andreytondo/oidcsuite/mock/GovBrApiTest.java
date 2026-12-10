package com.github.andreytondo.oidcsuite.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.vertx.core.json.JsonArray;

class GovBrApiTest {

    private RunningIdp running;
    private AuthorizationCodeFlow flow;
    private MockUser maria;
    private MockUser joao;

    @BeforeEach
    void start() throws Exception {
        running = RunningIdp.start(MockProfile.GOVBR);
        flow = new AuthorizationCodeFlow(running);
        maria = running.config().users().get(0);
        joao = running.config().users().get(1);
    }

    @AfterEach
    void stop() throws Exception {
        running.close();
    }

    @Test
    void pictureIsServedToTheOwnerOfTheAccessToken() {
        String accessToken = flow.signIn(maria).getString("access_token");

        HttpResponse<String> response = flow.getWithBearer(Paths.PICTURE, accessToken);

        assertEquals(200, response.statusCode());
        assertEquals(GovBrApiHandlers.PICTURE, response.body());
    }

    @Test
    void companiesListsTheCnpjsLinkedToTheCitizen() {
        String accessToken = flow.signIn(maria).getString("access_token");

        JsonArray companies = new JsonArray(flow.getWithBearer(Paths.COMPANIES, accessToken).body());

        assertEquals(1, companies.size());
        assertEquals("12345678000195", companies.getJsonObject(0).getString("cnpj"));
        assertEquals("Empresa Ouro Ltda", companies.getJsonObject(0).getString("razaoSocial"));
    }

    @Test
    void citizenWithoutCompaniesGetsAnEmptyList() {
        String accessToken = flow.signIn(joao).getString("access_token");

        assertEquals("[]", flow.getWithBearer(Paths.COMPANIES, accessToken).body());
    }

    @Test
    void apisRejectUnknownAccessTokens() {
        assertEquals(401, flow.getWithBearer(Paths.PICTURE, "unknown").statusCode());
        assertEquals(401, flow.getWithBearer(Paths.COMPANIES, "unknown").statusCode());
    }
}
