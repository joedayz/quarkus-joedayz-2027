package com.joedayz.ai;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.ServerErrorException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/assistant")
public class AssistantResource {

    @POST
    @Path("/{sessionId}")
    @Consumes(MediaType.TEXT_PLAIN)
    @Produces(MediaType.TEXT_PLAIN)
    public String chat(String sessionId, String question) {
        // TODO (paso 3): Llamar al asistente
        throw new ServerErrorException(Response.Status.NOT_IMPLEMENTED);
    }

    // TODO (paso 7): Agregar GET /assistant/{sessionId}/stream

    @POST
    @Path("/reviews")
    @Consumes(MediaType.TEXT_PLAIN)
    @Produces(MediaType.APPLICATION_JSON)
    public ReviewAnalysis analyze(String review) {
        // TODO (paso 6): Llamar al analizador de opiniones
        throw new ServerErrorException(Response.Status.NOT_IMPLEMENTED);
    }
}
