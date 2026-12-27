package com.joedayz.quarkus.async;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

@QuarkusTest
class GreetingResourceTest {
    @Test
    void testAsyncEndpoint() {
        given()
          .when().get("/async")
          .then()
             .statusCode(200)
             .body(is("Async response from virtual thread\n"));
    }

}