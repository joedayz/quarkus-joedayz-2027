package com.joedayz.ai;

import java.util.ArrayList;
import java.util.List;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.segment.TextSegment;

/**
 * Crea un fragmento por cada seccion "##" y le antepone el titulo del documento,
 * para que cada uno trate un solo tema y se entienda sin los demas.
 */
public class SectionSplitter implements DocumentSplitter {

    @Override
    public List<TextSegment> split(Document document) {
        String[] parts = document.text().split("\\n(?=## )");
        String title = parts[0].strip();
        List<TextSegment> segments = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            segments.add(TextSegment.from(title + "\n" + parts[i].strip(), document.metadata().copy()));
        }
        return segments;
    }
}
