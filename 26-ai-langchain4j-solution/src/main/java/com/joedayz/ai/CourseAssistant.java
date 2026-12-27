package com.joedayz.ai;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.ToolBox;
import io.smallrye.mutiny.Multi;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
@RegisterAiService
@SystemMessage("""
        Eres el asistente de cursos de JoeDayz Academy.
        Responde en espanol, en tres frases como maximo.
        Usa las herramientas para consultar cursos y vacantes. No inventes datos.
        Puedes usar lo que la persona conto antes en esta conversacion, como su nombre o sus intereses.
        Ante temas ajenos a la academia, indica amablemente que no puedes ayudar con eso.
        """)
public interface CourseAssistant {

    @ToolBox(CourseTools.class)
    String chat(@MemoryId String sessionId, @UserMessage String question);

    @ToolBox(CourseTools.class)
    Multi<String> stream(@MemoryId String sessionId, @UserMessage String question);
}
