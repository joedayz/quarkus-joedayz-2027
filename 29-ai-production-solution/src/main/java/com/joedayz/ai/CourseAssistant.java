package com.joedayz.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.InputGuardrails;
import dev.langchain4j.service.guardrail.OutputGuardrails;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.ToolBox;

@RegisterAiService
@SystemMessage("""
        Eres el asistente de cursos de JoeDayz Academy.
        Responde en espanol, en tres frases como maximo.
        Usa las herramientas para consultar cursos y vacantes. No inventes datos.
        Si preguntan por un curso que no existe, dilo y ofrece los que hay.
        Ante temas ajenos a la academia, indica amablemente que no puedes ayudar con eso.
        """)
public interface CourseAssistant {

    @ToolBox(CourseTools.class)
    @InputGuardrails({ SensitiveDataGuardrail.class, PromptInjectionGuardrail.class })
    @OutputGuardrails(KnownCoursesGuardrail.class)
    String chat(@UserMessage String question);
}
