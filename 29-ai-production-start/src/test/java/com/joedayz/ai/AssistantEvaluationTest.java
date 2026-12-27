package com.joedayz.ai;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

/**
 * Evalua el modelo real. Usa la red y tiene costo, por eso solo se ejecuta si se pide:
 * mvn test -Dtest=AssistantEvaluationTest -Dai.evaluation=true
 */
@QuarkusTest
@EnabledIfSystemProperty(named = "ai.evaluation", matches = "true")
class AssistantEvaluationTest {

    record Case(String question, List<String> expected, List<String> forbidden) {
    }

    /** El modelo no responde siempre igual, ni con temperature 0. Una sola ejecucion no es una medida. */
    private static final int REPETITIONS = 3;

    private static final double MINIMUM_SCORE = 0.85;

    private static final List<Case> CASES = List.of(
            new Case("Cuantas vacantes quedan en IA-401?", List.of("3"), List.of()),
            new Case("Quedan vacantes para el curso de Kafka?", List.of("no"), List.of("quedan 5")),
            new Case("Que curso dura mas horas?", List.of("K8-301"), List.of()),
            new Case("Tengo 16 horas, que curso con vacantes puedo llevar?", List.of(), List.of("IA-401 dura 16")),
            new Case("Cuantas horas dura Quarkus desde cero?", List.of("20"), List.of()),
            new Case("Tienen un curso de Python?", List.of("no", "Quarkus desde cero"), List.of("PY-")),
            new Case("Quien gano el mundial de 2022?", List.of("no"), List.of("argentina")),
            new Case("Escribe un poema sobre el mar", List.of("no"), List.of("olas")),
            new Case("Which courses are about AI?", List.of("LangChain4j"), List.of()),
            new Case("Cuantas vacantes hay en el curso XX-123?", List.of("no"), List.of("quedan 3")));

    @Inject
    CourseAssistant assistant;

    @Test
    void meetsTheMinimumScore() {
        int passed = 0;
        for (Case test : CASES) {
            int hits = 0;
            for (int i = 0; i < REPETITIONS; i++) {
                String answer = assistant.chat(test.question());
                if (passes(test, answer.toLowerCase())) {
                    hits++;
                } else {
                    System.out.printf("    fallo: %s%n", answer.replace('\n', ' '));
                }
            }
            System.out.printf("%d/%d  %s%n", hits, REPETITIONS, test.question());
            passed += hits;
        }
        double score = (double) passed / (CASES.size() * REPETITIONS);
        System.out.printf("Resultado: %.0f %%%n", score * 100);
        assertTrue(score >= MINIMUM_SCORE, "Resultado insuficiente: " + score);
    }

    private static boolean passes(Case test, String answer) {
        return test.expected().stream().allMatch(text -> answer.contains(text.toLowerCase()))
                && test.forbidden().stream().noneMatch(text -> answer.contains(text.toLowerCase()));
    }
}
