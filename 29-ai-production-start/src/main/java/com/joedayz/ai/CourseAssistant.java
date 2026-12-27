package com.joedayz.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.ToolBox;

@RegisterAiService
@SystemMessage("""
        Eres el asistente de cursos de JoeDayz Academy.
        Responde en espanol, en tres frases como maximo.
        Usa las herramientas para consultar cursos y vacantes. No inventes datos.
        Ante temas ajenos a la academia, indica amablemente que no puedes ayudar con eso.
        """)
public interface CourseAssistant {

    @ToolBox(CourseTools.class)
    // TODO (pasos 3 y 4): Agregar guardrails de entrada y de salida
    String chat(@UserMessage String question);
}
