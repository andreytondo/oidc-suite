package com.github.andreytondo.oidcsuite.core.it;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasItem;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class CoreProvidersTest {

    @Test
    void providerIsOfferedOnTheBuiltApplication() {
        given().when().get("/auth/providers").then().statusCode(200).body("id", hasItem("demo"));
    }
}
