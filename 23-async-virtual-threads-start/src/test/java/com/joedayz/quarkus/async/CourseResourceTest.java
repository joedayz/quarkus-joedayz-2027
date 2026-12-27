package com.joedayz.quarkus.async;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class CourseResourceTest {

    @TestHTTPResource("/courses/")
    URI courses;

    @Test
    void returnsCourseSummary() {
        given()
                .when().get("/courses/1")
                .then()
                .statusCode(200)
                .body("price", is(101.0f))
                .body("rating", is(4.0f));
    }

    @Test
    void runsOnVirtualThread() {
        given()
                .when().get("/courses/1")
                .then()
                .statusCode(200)
                .body("virtualThread", is(true));
    }

    @Test
    void handlesConcurrentRequests() {
        Duration elapsed = sendConcurrentRequests(40);

        assertTrue(elapsed.toMillis() < 2500, "40 peticiones tardaron " + elapsed.toMillis() + " ms");
    }

    @Test
    void respectsPriceProviderLimit() {
        sendConcurrentRequests(40);

        int peak = Integer.parseInt(given().when().get("/courses/peak").asString());
        assertTrue(peak <= 20, "El proveedor de precios recibio " + peak + " llamadas simultaneas");
    }

    private Duration sendConcurrentRequests(int count) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            long start = System.nanoTime();
            List<CompletableFuture<Integer>> responses = IntStream.rangeClosed(1, count)
                    .mapToObj(id -> HttpRequest.newBuilder(courses.resolve(String.valueOf(id))).build())
                    .map(request -> client.sendAsync(request, BodyHandlers.discarding())
                            .thenApply(response -> response.statusCode()))
                    .toList();
            boolean allOk = responses.stream().allMatch(response -> response.join() == 200);
            assertTrue(allOk, "Alguna peticion no devolvio 200");
            return Duration.ofNanos(System.nanoTime() - start);
        }
    }
}
