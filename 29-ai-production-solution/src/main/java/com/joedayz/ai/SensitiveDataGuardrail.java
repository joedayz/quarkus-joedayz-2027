package com.joedayz.ai;

import java.util.regex.Pattern;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import jakarta.enterprise.context.ApplicationScoped;

/** Impide que un numero de tarjeta salga hacia el proveedor del modelo. */
@ApplicationScoped
public class SensitiveDataGuardrail implements InputGuardrail {

    private static final Pattern CARD_NUMBER = Pattern.compile("\\b(?:\\d[ -]?){13,19}\\b");

    @Override
    public InputGuardrailResult validate(UserMessage message) {
        if (CARD_NUMBER.matcher(message.singleText()).find()) {
            return fatal("No incluyas numeros de tarjeta en el mensaje");
        }
        return success();
    }
}
