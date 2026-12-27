package com.joedayz.catalog;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class CourseCatalog {

    private final List<Course> courses = List.of(
            new Course("QK-101", "Quarkus desde cero", 20, "basico"),
            new Course("KF-201", "Eventos con Kafka", 16, "intermedio"),
            new Course("K8-301", "Kubernetes para desarrolladores", 24, "intermedio"),
            new Course("IA-401", "IA con LangChain4j", 18, "intermedio"));

    private final Map<String, Integer> seats = Map.of("QK-101", 5, "KF-201", 0, "K8-301", 12, "IA-401", 3);

    public List<Course> all() {
        return courses;
    }

    public Optional<Integer> availableSeats(String code) {
        return Optional.ofNullable(seats.get(code.toUpperCase()));
    }
}
