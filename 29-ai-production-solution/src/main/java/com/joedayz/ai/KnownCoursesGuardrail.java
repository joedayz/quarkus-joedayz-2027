package com.joedayz.ai;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailRequest;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/** Si la respuesta menciona un curso que no existe, pide al modelo que la corrija. */
@ApplicationScoped
public class KnownCoursesGuardrail implements OutputGuardrail {

    private static final Pattern COURSE_CODE = Pattern.compile("\\b[A-Z][A-Z0-9]-\\d{3}\\b");

    @Inject
    CourseCatalog catalog;

    @Override
    public OutputGuardrailResult validate(OutputGuardrailRequest request) {
        String question = question(request);
        List<String> unknown = codes(request.responseFromLLM().aiMessage().text())
                .filter(code -> catalog.availableSeats(code).isEmpty())
                // Repetir un codigo que escribio la persona es valido: "El curso XX-123 no existe"
                .filter(code -> !question.toUpperCase().contains(code))
                .distinct()
                .toList();
        if (unknown.isEmpty()) {
            return success();
        }
        Log.warnf("La respuesta menciona cursos inexistentes: %s", unknown);
        return reprompt("Cursos inexistentes: " + unknown,
                "Los cursos " + unknown + " no existen. Responde de nuevo usando solo cursos del catalogo.");
    }

    private static Stream<String> codes(String text) {
        return text == null ? Stream.empty() : COURSE_CODE.matcher(text).results().map(MatchResult::group);
    }

    private static String question(OutputGuardrailRequest request) {
        return String.valueOf(request.requestParams().invocationContext().methodArguments());
    }
}
