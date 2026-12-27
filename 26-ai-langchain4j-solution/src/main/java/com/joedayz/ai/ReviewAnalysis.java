package com.joedayz.ai;

import dev.langchain4j.model.output.structured.Description;

public record ReviewAnalysis(
        Sentiment sentiment,
        @Description("Resumen en una sola frase") String summary,
        @Description("true si alguien del equipo deberia contactar al estudiante") boolean requiresAttention) {

    public enum Sentiment {
        POSITIVE, NEUTRAL, NEGATIVE
    }
}
