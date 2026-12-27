package com.joedayz.ai;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import io.quarkus.logging.Log;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

@ApplicationScoped
public class DocumentIngestor {

    static final String SOURCE = "source";

    @Inject
    EmbeddingStore<TextSegment> store;

    @Inject
    EmbeddingModel embeddingModel;

    @ConfigProperty(name = "rag.documents")
    List<String> documents;

    void onStart(@Observes StartupEvent event) {
        ingest();
    }

    public void ingest() {
        // Evita duplicados al reiniciar. Con muchos documentos conviene actualizar solo los que cambian.
        store.removeAll();

        EmbeddingStoreIngestor.builder()
                .embeddingStore(store)
                .embeddingModel(embeddingModel)
                .documentSplitter(new SectionSplitter())
                .build()
                .ingest(documents.stream().map(DocumentIngestor::load).toList());

        Log.infof("Documentos indexados: %s", documents);
    }

    private static Document load(String name) {
        try (InputStream input = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream("documents/" + name)) {
            if (input == null) {
                throw new IllegalArgumentException("No existe el documento " + name);
            }
            String text = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            return Document.from(text, Metadata.from(SOURCE, name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
