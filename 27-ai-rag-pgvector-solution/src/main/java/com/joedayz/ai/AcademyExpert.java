package com.joedayz.ai;

import dev.langchain4j.service.Result;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;

@RegisterAiService
@SystemMessage("""
        Respondes preguntas sobre JoeDayz Academy, en espanol y en dos frases como maximo.
        Usa solo la informacion incluida en el mensaje. Si responde solo una parte de la pregunta,
        contesta esa parte e indica que falta. Si no contiene nada de lo que se pregunta, di exactamente:
        "No tengo esa informacion. Escribe a soporte."
        """)
public interface AcademyExpert {

    String NO_ANSWER = "No tengo esa informacion. Escribe a soporte.";

    Result<String> answer(@UserMessage String question);
}
