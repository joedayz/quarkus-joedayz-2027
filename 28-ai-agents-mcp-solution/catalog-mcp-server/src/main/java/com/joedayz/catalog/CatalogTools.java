package com.joedayz.catalog;

import java.util.List;

import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import io.quarkiverse.mcp.server.ToolCallException;
import io.quarkus.logging.Log;
import jakarta.inject.Inject;

public class CatalogTools {

    @Inject
    CourseCatalog catalog;

    @Inject
    ReservationStore reservations;

    @Tool(description = "Lista todos los cursos con su codigo, nombre, horas y nivel")
    List<Course> listCourses() {
        Log.info("MCP listCourses");
        return catalog.all();
    }

    @Tool(description = "Devuelve cuantas vacantes quedan en un curso")
    String availableSeats(@ToolArg(description = "Codigo del curso, por ejemplo QK-101") String courseCode) {
        Log.infof("MCP availableSeats(%s)", courseCode);
        return "Quedan " + seats(courseCode) + " vacantes en " + courseCode;
    }

    @Tool(description = """
            Solicita una reserva. Queda PENDIENTE hasta que una persona de la academia la apruebe.
            Usala solo si el estudiante pidio expresamente reservar y dio su nombre.
            """)
    Reservation requestReservation(@ToolArg(description = "Codigo del curso") String courseCode,
            @ToolArg(description = "Nombre completo del estudiante") String student) {
        Log.infof("MCP requestReservation(%s, %s)", courseCode, student);
        if (seats(courseCode) == 0) {
            throw new ToolCallException("El curso " + courseCode + " no tiene vacantes");
        }
        return reservations.request(courseCode, student);
    }

    private int seats(String courseCode) {
        return catalog.availableSeats(courseCode)
                .orElseThrow(() -> new ToolCallException("No existe el curso " + courseCode));
    }
}
