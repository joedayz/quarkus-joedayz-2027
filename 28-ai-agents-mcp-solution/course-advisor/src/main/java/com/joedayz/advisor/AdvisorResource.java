package com.joedayz.advisor;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/")
@Consumes(MediaType.TEXT_PLAIN)
@Produces(MediaType.TEXT_PLAIN)
public class AdvisorResource {

    @Inject
    AdvisorAgent advisor;

    @Inject
    StudyPlanner planner;

    @POST
    @Path("/advisor/{sessionId}")
    public String chat(String sessionId, String message) {
        return advisor.chat(sessionId, message);
    }

    @POST
    @Path("/plans")
    public String plan(String request) {
        return planner.plan(request);
    }
}
