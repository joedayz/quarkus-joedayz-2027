package com.joedayz.advisor;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.mcp.runtime.McpToolBox;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
@RegisterAiService
public interface CourseSelector {

    @Agent(description = "Elige el curso mas adecuado con vacantes", outputKey = "course")
    @UserMessage("""
            Elige UN curso del catalogo para este perfil. Comprueba que tenga vacantes.
            Responde con el codigo, el nombre, las horas y el motivo en una frase.
            Perfil: {{profile}}
            """)
    @McpToolBox("catalog")
    String select(String profile);
}
