package com.joedayz.advisor;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.service.UserMessage;

public interface ProfileAnalyst {

    @Agent(description = "Resume el perfil del estudiante", outputKey = "profile")
    @UserMessage("""
            Resume en dos lineas el perfil de este estudiante: experiencia, objetivo y horas disponibles.
            Si falta algun dato, indicalo. No recomiendes nada.
            <mensaje>{{request}}</mensaje>
            """)
    String analyze(String request);
}
