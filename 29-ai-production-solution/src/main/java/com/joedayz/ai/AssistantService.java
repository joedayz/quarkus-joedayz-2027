package com.joedayz.ai;

import java.time.temporal.ChronoUnit;

import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Timeout;

import dev.langchain4j.guardrail.InputGuardrailException;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class AssistantService {

    @Inject
    CourseAssistant assistant;

    @Timeout(value = 20, unit = ChronoUnit.SECONDS)
    @CircuitBreaker(requestVolumeThreshold = 6, delay = 10, delayUnit = ChronoUnit.SECONDS,
            skipOn = InputGuardrailException.class)
    @Fallback(fallbackMethod = "unavailable", skipOn = InputGuardrailException.class)
    public Reply ask(String question) {
        return new Reply(assistant.chat(question), false);
    }

    Reply unavailable(String question, Throwable cause) {
        Log.warn("El asistente no esta disponible", cause);
        return new Reply("El asistente no esta disponible. Consulta el catalogo en /courses.", true);
    }
}
