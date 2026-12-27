package com.joedayz.quarkus.async;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/courses")
@Produces(MediaType.APPLICATION_JSON)
public class CourseResource {

    @Inject
    CatalogClient catalog;

    // TODO (paso 3): Ejecutar este metodo en un virtual thread
    // TODO (paso 4): Pedir el precio y la valoracion en paralelo
    @GET
    @Path("/{id}")
    public CourseSummary get(long id) {
        double price = catalog.price(id);
        double rating = catalog.rating(id);
        return new CourseSummary(id, price, rating, Thread.currentThread().isVirtual());
    }

    @GET
    @Path("/peak")
    @Produces(MediaType.TEXT_PLAIN)
    public int peak() {
        return catalog.peakPriceCalls();
    }
}
