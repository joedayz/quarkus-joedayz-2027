# LAB 27: RAG CON POSTGRESQL Y PGVECTOR

**Autor:** José Díaz
**Github Repo:** https://github.com/joedayz/quarkus-joedayz-2027.git

## Objetivo

Lograr que el modelo responda con la información de tus documentos, cite de dónde la obtuvo y reconozca cuándo no sabe.

## Prerrequisitos

- Podman o Docker en ejecución: Dev Services inicia PostgreSQL con pgvector.

## Preparar tu clave de OpenAI

1. Crea una clave en https://platform.openai.com/api-keys y **fija un límite de gasto mensual**. El uso de la API se factura aparte de ChatGPT Plus.
2. Defínela como variable de entorno en la terminal donde ejecutarás la aplicación:

```bash
# Linux y macOS
export OPENAI_API_KEY=tu-clave
```

```powershell
# Windows (PowerShell)
$env:OPENAI_API_KEY="tu-clave"
```

**Nunca escribas la clave en `application.properties` ni la subas a git.** Los tests automáticos no la necesitan: usan un modelo simulado.

> **¿Sin clave de OpenAI?** Puedes usar un modelo local con Ollama. Consulta el apéndice C del libro.

## El punto de partida

En `src/main/resources/documents` hay tres documentos: el reglamento, las preguntas frecuentes y el sílabo de IA-401. **Léelos**: necesitas saber qué contienen para juzgar las respuestas.

`DocumentIngestor` los carga, pero todavía no los indexa. `AskResource` responde 501.

## Paso 1: Ejecutar los tests

```bash
mvn test
```

Fallan los 3.

## Paso 2: Configurar los embeddings

En `application.properties`:

```properties
quarkus.langchain4j.openai.embedding-model.model-name=text-embedding-3-small
quarkus.langchain4j.pgvector.dimension=1536
```

La dimensión depende del modelo. Si no coinciden, falla al guardar.

## Paso 3: Indexar los documentos

Crea `SectionSplitter`, que divide cada documento por secciones:

```java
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
```

En `DocumentIngestor`, inyecta el almacén y el modelo de embeddings, y completa `ingest`:

```java
@Inject
EmbeddingStore<TextSegment> store;

@Inject
EmbeddingModel embeddingModel;
```

```java
public void ingest() {
    store.removeAll();

    EmbeddingStoreIngestor.builder()
            .embeddingStore(store)
            .embeddingModel(embeddingModel)
            .documentSplitter(new SectionSplitter())
            .build()
            .ingest(documents.stream().map(DocumentIngestor::load).toList());

    Log.infof("Documentos indexados: %s", documents);
}
```

## Paso 4: Buscar, todavía sin modelo de chat

Crea `Retrieval`:

```java
package com.joedayz.ai;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

public class Retrieval {

    @Produces
    @ApplicationScoped
    ContentRetriever contentRetriever(EmbeddingStore<TextSegment> store, EmbeddingModel embeddingModel,
            @ConfigProperty(name = "rag.max-results") int maxResults,
            @ConfigProperty(name = "rag.min-score") double minScore) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(store)
                .embeddingModel(embeddingModel)
                .maxResults(maxResults)
                .minScore(minScore)
                .build();
    }

    @Produces
    @ApplicationScoped
    RetrievalAugmentor retrievalAugmentor(ContentRetriever contentRetriever) {
        return DefaultRetrievalAugmentor.builder().contentRetriever(contentRetriever).build();
    }
}
```

Completa el método `matches` de `AskResource`:

```java
@Inject
ContentRetriever retriever;
```

```java
return retriever.retrieve(Query.from(question)).stream()
        .map(content -> new Match(
                (Double) content.metadata().get(ContentMetadata.SCORE),
                content.textSegment().metadata().getString(DocumentIngestor.SOURCE),
                content.textSegment().text()))
        .toList();
```

```bash
mvn quarkus:dev
curl "http://localhost:8080/ask/matches?question=me+devuelven+el+dinero"
```

**Observa:** la pregunta dice «dinero» y el documento habla de «devoluciones» y «pago». La búsqueda es por significado, no por palabras.

## Paso 5: Calibrar

Anota la puntuación más alta de cada pregunta:

| Pregunta | ¿Está en los documentos? | Referencia | Tu resultado |
|---|---|---:|---|
| ¿Me devuelven el dinero si ya empezaron las clases? | Sí | 0,807 | |
| ¿Qué laptop me recomiendan? | Sí | 0,673 | |
| ¿Tienen estacionamiento? | **No** | 0,691 | |
| ¿Quién ganó el mundial de 2022? | No | 0,582 | |

**Analiza:** «estacionamiento» puntúa más que «laptop». Ningún valor de `rag.min-score` separa todas las que tienen respuesta de las que no. El umbral descarta lo muy lejano; lo demás lo debe decidir el modelo.

## Paso 6: Responder

Crea `AcademyExpert`:

```java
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
```

Y completa `AskResource`. Este es el resultado final:

```java
package com.joedayz.ai;

import java.util.List;

import org.jboss.resteasy.reactive.RestQuery;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.service.Result;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/ask")
@Produces(MediaType.APPLICATION_JSON)
public class AskResource {

    public record Match(double score, String source, String text) {
    }

    @Inject
    AcademyExpert expert;

    @Inject
    ContentRetriever retriever;

    @GET
    public Answer ask(@RestQuery String question) {
        Result<String> result = expert.answer(requireText(question));
        boolean answered = result.sources() != null && !AcademyExpert.NO_ANSWER.equals(result.content());
        List<String> sources = answered
                ? result.sources().stream().map(AskResource::source).distinct().toList()
                : List.of();
        return new Answer(result.content(), sources);
    }

    /** Muestra que fragmentos se recuperan, sin llamar al modelo de chat. */
    @GET
    @Path("/matches")
    public List<Match> matches(@RestQuery String question) {
        return retriever.retrieve(Query.from(requireText(question))).stream()
                .map(content -> new Match(
                        (Double) content.metadata().get(ContentMetadata.SCORE),
                        source(content),
                        content.textSegment().text()))
                .toList();
    }

    private static String requireText(String question) {
        if (question == null || question.isBlank()) {
            throw new BadRequestException("Falta el parametro question");
        }
        return question;
    }

    private static String source(Content content) {
        TextSegment segment = content.textSegment();
        return segment.metadata().getString(DocumentIngestor.SOURCE);
    }
}
```

Quarkus encuentra el `RetrievalAugmentor` y lo aplica al servicio de IA sin más configuración.

```bash
curl "http://localhost:8080/ask?question=cuanto+cuesta+y+puedo+pagar+en+cuotas"
curl "http://localhost:8080/ask?question=tienen+estacionamiento"
```

## Paso 7: Romper y entender

1. Cambia `rag.max-results` a `3` y pregunta *¿Cuándo son las clases de IA y qué debo saber antes?* La respuesta está en dos secciones distintas.
2. Vuelve a `5` y compara.

## Paso 8: Verificar

```bash
mvn test
```

```
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
```

Los tests usan `WordCountEmbeddingModel`, que compara palabras en lugar de significados. Es gratuito y predecible, suficiente para comprobar que las piezas están bien conectadas.

## En producción

Dev Services prepara la base de datos por ti. En un PostgreSQL propio, un administrador debe activar la extensión antes de iniciar la aplicación:

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

Amazon RDS y Aurora la incluyen. Si falta, verás `type "vector" does not exist`.

---

**Enjoy!**

**Joe**
