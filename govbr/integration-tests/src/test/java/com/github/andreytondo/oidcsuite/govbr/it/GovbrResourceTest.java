package com.github.andreytondo.oidcsuite.govbr.it;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
public class GovbrResourceTest {

    @Test
    public void testHelloEndpoint() {
        given()
                .when().get("/govbr")
                .then()
                .statusCode(200)
                .body(is("Hello govbr"));
    }
}
