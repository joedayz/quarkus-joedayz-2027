package com.joedayz.catalog;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkiverse.mcp.server.test.McpAssured;
import io.quarkiverse.mcp.server.test.McpAssured.McpStreamableTestClient;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class CatalogToolsTest {

    McpStreamableTestClient client;

    @BeforeEach
    void connect() {
        client = McpAssured.newConnectedStreamableClient();
    }

    @Test
    void publishesOnlyTheSafeTools() {
        client.when()
                .toolsList(page -> {
                    Set<String> names = page.tools().stream().map(tool -> tool.name()).collect(Collectors.toSet());
                    assertEquals(Set.of("listCourses", "availableSeats", "requestReservation"), names);
                })
                .thenAssertResults();
    }

    @Test
    void returnsAvailableSeats() {
        client.when()
                .toolsCall("availableSeats", Map.of("courseCode", "IA-401"), response -> {
                    assertFalse(response.isError());
                    assertEquals("Quedan 3 vacantes en IA-401", response.firstContent().asText().text());
                })
                .thenAssertResults();
    }

    @Test
    void rejectsReservationsWithoutSeats() {
        client.when()
                .toolsCall("requestReservation", Map.of("courseCode", "KF-201", "student", "Ana Paz"), response -> {
                    assertTrue(response.isError());
                    assertTrue(response.firstContent().asText().text().contains("no tiene vacantes"));
                })
                .thenAssertResults();
    }

    @Test
    void reservationsStayPendingUntilSomeoneApprovesThem() {
        client.when()
                .toolsCall("requestReservation", Map.of("courseCode", "IA-401", "student", "Luis Rey"),
                        response -> assertTrue(response.firstContent().asText().text().contains("PENDING")))
                .thenAssertResults();

        given().when().get("/reservations").then().statusCode(200).body("status", hasItem("PENDING"));
        int id = given().when().get("/reservations").then().extract().path("[0].id");
        given().when().post("/reservations/" + id + "/approve").then().statusCode(200);
        given().when().get("/reservations").then().body("status", hasItem("APPROVED"));
    }
}
