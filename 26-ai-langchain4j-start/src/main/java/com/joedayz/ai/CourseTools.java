package com.joedayz.ai;

import java.util.List;

import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class CourseTools {

    @Inject
    CourseCatalog catalog;

    // TODO (paso 4): Publicar este metodo como herramienta
    public List<Course> listCourses() {
        Log.info("Tool listCourses");
        return catalog.all();
    }

    // TODO (paso 4): Publicar este metodo como herramienta y describir su parametro
    public String availableSeats(String courseCode) {
        Log.infof("Tool availableSeats(%s)", courseCode);
        return catalog.availableSeats(courseCode)
                .map(seats -> "Quedan " + seats + " vacantes en " + courseCode)
                .orElse("No existe un curso con el codigo " + courseCode);
    }
}
