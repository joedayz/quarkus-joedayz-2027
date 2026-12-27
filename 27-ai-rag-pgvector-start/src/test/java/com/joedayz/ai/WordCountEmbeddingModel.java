package com.joedayz.ai;

import java.text.Normalizer;
import java.util.List;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Sustituye al modelo real en los tests: dos textos se parecen si comparten palabras.
 * No entiende sinonimos, pero es gratuito, rapido y predecible.
 */
@Mock
@ApplicationScoped
public class WordCountEmbeddingModel implements EmbeddingModel {

    private static final int DIMENSION = 1536;

    @Override
    public Response<List<Embedding>> embedAll(List<TextSegment> segments) {
        return Response.from(segments.stream().map(segment -> embed(segment.text()).content()).toList());
    }

    @Override
    public Response<Embedding> embed(String text) {
        float[] vector = new float[DIMENSION];
        vector[0] = 0.01f;
        String plain = Normalizer.normalize(text.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        for (String word : plain.split("[^a-z0-9]+")) {
            if (word.length() > 3) {
                vector[Math.floorMod(word.hashCode(), DIMENSION)] += 1;
            }
        }
        return Response.from(Embedding.from(vector));
    }

    @Override
    public int dimension() {
        return DIMENSION;
    }
}
