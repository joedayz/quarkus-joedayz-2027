package com.joedayz.advisor;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.ServerErrorException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/")
@Consumes(MediaType.TEXT_PLAIN)
@Produces(MediaType.TEXT_PLAIN)
public class AdvisorResource {

    @POST
    @Path("/advisor/{sessionId}")
    public String chat(String sessionId, String message) {
        // TODO (paso 5)
        throw new ServerErrorException(Response.Status.NOT_IMPLEMENTED);
    }

    @POST
    @Path("/plans")
    public String plan(String request) {
        // TODO (paso 8)
        throw new ServerErrorException(Response.Status.NOT_IMPLEMENTED);
    }
}
