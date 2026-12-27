package com.joedayz.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class CourseToolsTest {

    @Inject
    CourseTools tools;

    @Test
    void listsAllCourses() {
        assertEquals(4, tools.listCourses().size());
    }

    @Test
    void returnsAvailableSeats() {
        assertEquals("Quedan 5 vacantes en QK-101", tools.availableSeats("QK-101"));
    }

    @Test
    void explainsWhenTheCourseDoesNotExist() {
        assertTrue(tools.availableSeats("XX-999").contains("No existe"));
    }
}
