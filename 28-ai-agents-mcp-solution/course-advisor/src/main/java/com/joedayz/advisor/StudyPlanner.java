package com.joedayz.advisor;

import dev.langchain4j.agentic.declarative.SequenceAgent;

/** Flujo fijo: los pasos y su orden los define el codigo, no el modelo. */
public interface StudyPlanner {

    @SequenceAgent(outputKey = "plan", subAgents = { ProfileAnalyst.class, CourseSelector.class, PlanWriter.class })
    String plan(String request);
}
