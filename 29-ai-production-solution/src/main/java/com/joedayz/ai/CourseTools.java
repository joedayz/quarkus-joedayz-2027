package com.joedayz.ai;

import java.util.List;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class CourseTools {

    @Inject
    CourseCatalog catalog;

    @Tool("Lista todos los cursos con su codigo, nombre y duracion en horas")
    public List<Course> listCourses() {
        Log.info("Tool listCourses");
        return catalog.all();
    }

    @Tool("Devuelve cuantas vacantes quedan en un curso")
    public String availableSeats(@P("Codigo del curso, por ejemplo QK-101") String courseCode) {
        Log.infof("Tool availableSeats(%s)", courseCode);
        return catalog.availableSeats(courseCode)
                .map(seats -> "Quedan " + seats + " vacantes en " + courseCode)
                .orElse("No existe un curso con el codigo " + courseCode);
    }
}
