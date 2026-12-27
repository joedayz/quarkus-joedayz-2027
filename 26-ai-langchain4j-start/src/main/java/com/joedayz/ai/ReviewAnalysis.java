package com.joedayz.ai;

// TODO (paso 6): Describir los campos que no se explican por su nombre
public record ReviewAnalysis(Sentiment sentiment, String summary, boolean requiresAttention) {

    public enum Sentiment {
        POSITIVE, NEUTRAL, NEGATIVE
    }
}
