package com.joedayz.advisor;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.service.UserMessage;

public interface PlanWriter {

    @Agent(description = "Escribe el plan de estudio", outputKey = "plan")
    @UserMessage("""
            Escribe un plan de estudio semanal en espanol, con cuatro puntos como maximo.
            Respeta las horas disponibles del perfil y usa solo el curso indicado.
            Perfil: {{profile}}
            Curso: {{course}}
            """)
    String write(String profile, String course);
}
