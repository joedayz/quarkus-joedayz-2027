package com.joedayz.advisor;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.mcp.runtime.McpToolBox;
import jakarta.enterprise.context.ApplicationScoped;

/** El modelo decide que herramientas usar y en que orden. */
@ApplicationScoped
@RegisterAiService(maxSequentialToolInvocations = 5)
@SystemMessage("""
        Eres el asesor de JoeDayz Academy. Responde en espanol, en tres frases como maximo.
        Consulta el catalogo con las herramientas. No inventes cursos, vacantes ni reservas.
        Solicita una reserva solo si la persona lo pide de forma expresa e indica su nombre.
        Al solicitarla, aclara que queda pendiente de aprobacion.
        """)
public interface AdvisorAgent {

    @McpToolBox("catalog")
    String chat(@MemoryId String sessionId, @UserMessage String message);
}
