package com.joedayz.ai;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import io.quarkus.logging.Log;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

@ApplicationScoped
public class DocumentIngestor {

    static final String SOURCE = "source";

    @ConfigProperty(name = "rag.documents")
    List<String> documents;

    void onStart(@Observes StartupEvent event) {
        ingest();
    }

    public void ingest() {
        List<Document> loaded = documents.stream().map(DocumentIngestor::load).toList();
        // TODO (paso 3): Dividir los documentos, calcular sus embeddings y guardarlos
        Log.warnf("Documentos leidos, pero sin indexar: %s", loaded.size());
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
