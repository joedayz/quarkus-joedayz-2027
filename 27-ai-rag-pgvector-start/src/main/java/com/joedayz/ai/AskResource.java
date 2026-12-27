package com.joedayz.ai;

import java.util.List;

import org.jboss.resteasy.reactive.RestQuery;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.ServerErrorException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/ask")
@Produces(MediaType.APPLICATION_JSON)
public class AskResource {

    public record Match(double score, String source, String text) {
    }

    @GET
    public Answer ask(@RestQuery String question) {
        // TODO (paso 6): Responder con el modelo y devolver las fuentes
        throw new ServerErrorException(Response.Status.NOT_IMPLEMENTED);
    }

    /** Muestra que fragmentos se recuperan, sin llamar al modelo de chat. */
    @GET
    @Path("/matches")
    public List<Match> matches(@RestQuery String question) {
        // TODO (paso 4): Devolver los fragmentos recuperados
        throw new ServerErrorException(Response.Status.NOT_IMPLEMENTED);
    }
}
