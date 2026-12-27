package com.joedayz.ai;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;

@Path("/")
public class AssistantResource {

    @Inject
    AssistantService service;

    @Inject
    CourseCatalog catalog;

    @POST
    @Path("/assistant")
    @Consumes(MediaType.TEXT_PLAIN)
    public Reply ask(String question) {
        return service.ask(question);
    }

    @GET
    @Path("/courses")
    public List<Course> courses() {
        return catalog.all();
    }

    // TODO (paso 3): Responder 400 cuando un guardrail rechaza el mensaje
}
