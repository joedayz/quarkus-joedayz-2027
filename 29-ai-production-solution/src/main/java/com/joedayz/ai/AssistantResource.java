package com.joedayz.ai;

import java.util.List;
import java.util.Map;

import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import dev.langchain4j.guardrail.InputGuardrailException;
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

    @ServerExceptionMapper
    RestResponse<Map<String, String>> rejected(InputGuardrailException e) {
        return RestResponse.status(RestResponse.Status.BAD_REQUEST, Map.of("error", "Mensaje rechazado"));
    }
}
