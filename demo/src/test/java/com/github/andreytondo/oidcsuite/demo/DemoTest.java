package com.github.andreytondo.oidcsuite.demo;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class DemoTest {

    @Test
    void homePageIsServed() {
        given().when().get("/").then().statusCode(200).body(containsString("OIDC Suite"));
    }

    @Test
    void bothProvidersAreOffered() {
        given().when().get("/auth/providers").then().statusCode(200).body("id", hasItems("google", "govbr"));
    }

    @Test
    void currentUserIsUnauthorizedWithoutASession() {
        given().when().get("/auth/me").then().statusCode(401);
    }

    @Test
    void protectedApiSendsAnonymousUsersToLogin() {
        given().redirects().follow(false).when().get("/api/hello").then().statusCode(302);
    }
}
