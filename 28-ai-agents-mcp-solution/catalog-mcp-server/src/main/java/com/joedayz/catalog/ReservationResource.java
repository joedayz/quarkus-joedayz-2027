package com.joedayz.catalog;

import java.util.Collection;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

/** Uso exclusivo del personal: la aprobacion no se expone como herramienta. */
@Path("/reservations")
public class ReservationResource {

    @Inject
    ReservationStore reservations;

    @GET
    public Collection<Reservation> list() {
        return reservations.all();
    }

    @POST
    @Path("/{id}/approve")
    public Reservation approve(long id) {
        return reservations.approve(id).orElseThrow(NotFoundException::new);
    }
}
