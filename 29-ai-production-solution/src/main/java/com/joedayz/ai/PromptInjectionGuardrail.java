package com.joedayz.ai;

import java.util.regex.Pattern;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Rechaza los intentos mas evidentes. No es una defensa suficiente: la proteccion real
 * es que el asistente no tenga herramientas ni datos que puedan causar dano.
 */
@ApplicationScoped
public class PromptInjectionGuardrail implements InputGuardrail {

    private static final int MAX_LENGTH = 1000;

    private static final Pattern SUSPICIOUS = Pattern.compile(
            "(ignora|olvida|ignore|forget).{0,40}(instrucciones|reglas|instructions|rules)"
                    + "|(muestra|revela|reveal|show).{0,40}(prompt|instrucciones|instructions)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    @Override
    public InputGuardrailResult validate(UserMessage message) {
        String text = message.singleText();
        if (text.length() > MAX_LENGTH) {
            return fatal("El mensaje supera los " + MAX_LENGTH + " caracteres");
        }
        if (SUSPICIOUS.matcher(text).find()) {
            return fatal("El mensaje no esta permitido");
        }
        return success();
    }
}
