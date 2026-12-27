package com.joedayz.advisor;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

@QuarkusTest
class AdvisorResourceTest {

    @InjectMock
    AdvisorAgent advisor;

    @InjectMock
    StudyPlanner planner;

    @Test
    void sendsTheSessionAndTheMessageToTheAgent() {
        when(advisor.chat("ana", "Hola")).thenReturn("Hola, Ana");

        given().contentType(ContentType.TEXT).body("Hola")
                .when().post("/advisor/ana")
                .then().statusCode(200).body(is("Hola, Ana"));
    }

    @Test
    void returnsTheStudyPlan() {
        when(planner.plan("Tengo 6 horas")).thenReturn("Plan");

        given().contentType(ContentType.TEXT).body("Tengo 6 horas")
                .when().post("/plans")
                .then().statusCode(200).body(is("Plan"));
    }
}
