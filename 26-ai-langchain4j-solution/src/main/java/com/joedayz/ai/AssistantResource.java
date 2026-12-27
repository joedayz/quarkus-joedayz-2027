package com.joedayz.ai;

import io.smallrye.mutiny.Multi;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.jboss.resteasy.reactive.RestQuery;

@Path("/assistant")
public class AssistantResource {

    @Inject
    CourseAssistant assistant;

    @Inject
    ReviewAnalyzer reviewAnalyzer;

    @POST
    @Path("/{sessionId}")
    @Consumes(MediaType.TEXT_PLAIN)
    @Produces(MediaType.TEXT_PLAIN)
    public String chat(String sessionId, String question) {
        return assistant.chat(sessionId, question);
    }

    @GET
    @Path("/{sessionId}/stream")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    public Multi<String> stream(String sessionId, @RestQuery String question) {
        return assistant.stream(sessionId, question);
    }

    @POST
    @Path("/reviews")
    @Consumes(MediaType.TEXT_PLAIN)
    @Produces(MediaType.APPLICATION_JSON)
    public ReviewAnalysis analyze(String review) {
        return reviewAnalyzer.analyze(review);
    }
}
