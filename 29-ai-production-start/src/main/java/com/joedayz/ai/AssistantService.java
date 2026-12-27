package com.joedayz.ai;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class AssistantService {

    @Inject
    CourseAssistant assistant;

    // TODO (paso 5): Agregar timeout, circuit breaker y fallback
    public Reply ask(String question) {
        return new Reply(assistant.chat(question), false);
    }
}
