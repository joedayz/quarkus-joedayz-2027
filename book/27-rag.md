# Capítulo 27. RAG con PostgreSQL y pgvector

> **Laboratorio:** [`27-ai-rag-pgvector-start`](../27-ai-rag-pgvector-start) ·
> **Solución:** [`27-ai-rag-pgvector-solution`](../27-ai-rag-pgvector-solution)

**Al terminar este capítulo podrás:**

- decidir cuándo conviene usar RAG;
- explicar qué es un embedding y cómo se comparan;
- indexar documentos en PostgreSQL;
- responder citando las fuentes, o reconocer que no se sabe;
- medir antes de ajustar.

## El problema

Pregúntale a un modelo si tu academia devuelve el dinero. No puede saberlo: el reglamento está en tus archivos. Hay
varias formas de dárselo:

| Opción | Conviene cuando |
|---|---|
| Copiar todo en el prompt | Los documentos son pocos y cortos |
| **RAG**: buscar y copiar solo lo relevante | Hay muchos documentos, o cambian a menudo |
| Una herramienta | El dato está en una base de datos y tiene una consulta exacta |
| Reentrenar el modelo (*fine-tuning*) | Quieres cambiar el estilo o el formato, no enseñar datos |

RAG significa *Retrieval-Augmented Generation*: **buscar primero, responder después**.

```text
Indexar      documentos → fragmentos → embeddings → PostgreSQL
Responder    pregunta → embedding → fragmentos parecidos → modelo → respuesta y fuentes
```

## Embeddings

Un *embedding* es una lista de números que representa el significado de un texto. Dos textos con significado parecido
tienen listas parecidas, aunque no compartan palabras.

Al preguntar *«¿me devuelven el dinero si ya empezaron las clases?»*, el fragmento más cercano es el de devoluciones, con
una puntuación de 0,807. Una búsqueda por palabras no lo tendría tan fácil.

La extensión **pgvector** permite guardarlos y compararlos en PostgreSQL. No necesitas otra base de datos para empezar.

```properties
quarkus.langchain4j.openai.embedding-model.model-name=text-embedding-3-small
quarkus.langchain4j.pgvector.dimension=1536
```

Cada modelo genera vectores de un tamaño fijo, y la columna debe tener el mismo. **Si cambias de modelo de embeddings,
debes volver a indexar todo**: los números de uno no significan nada para otro.

## Indexar

### Cómo dividir

Un fragmento debe tener sentido por sí solo. Probamos dos formas:

| | Por tamaño fijo | Por secciones |
|---|---:|---:|
| Fragmentos | 6 | 12 |
| «¿Me devuelven el dinero...?» | 0,775 | **0,807** |
| «¿Qué laptop me recomiendan?» | 0,640 | **0,673** |

Dividir por tamaño mezcla temas en un mismo fragmento, y su embedding acaba representando un promedio. El laboratorio
divide por los títulos del documento y **repite el título en cada fragmento**, para que no pierda su contexto.

La mejor división depende de tus documentos. Un contrato, un chat y un manual no se cortan igual.

### Mantener el índice

El laboratorio borra e indexa todo en cada arranque. Es correcto para tres archivos. Con miles, indexa solo lo que
cambió y hazlo en un proceso aparte: cada embedding se paga, y varias réplicas arrancando a la vez se estorbarían.

## Recuperar

```java
@Produces
@ApplicationScoped
ContentRetriever retriever(EmbeddingStore<TextSegment> store, EmbeddingModel model,
        @ConfigProperty(name = "rag.max-results") int maxResults,
        @ConfigProperty(name = "rag.min-score") double minScore) { ... }
```

El laboratorio incluye `/ask/matches`, que muestra lo recuperado **sin llamar al modelo de chat**. Úsalo siempre primero:
si el fragmento correcto no aparece, ningún prompt lo arreglará.

### El umbral que no existe

Parece lógico buscar una puntuación mínima que separe lo que tiene respuesta de lo que no. Estos son los datos:

| Pregunta | ¿Está en los documentos? | Mejor puntuación |
|---|---|---:|
| ¿Me devuelven el dinero...? | Sí | 0,807 |
| ¿Tienen estacionamiento? | **No** | 0,691 |
| ¿Qué laptop me recomiendan? | Sí | 0,673 |
| ¿Quién ganó el mundial de 2022? | No | 0,582 |

«Estacionamiento» se parece a otras preguntas sobre la academia, y supera a una que sí tiene respuesta. **Ningún umbral
las separa.** Hacen falta dos filtros:

1. `rag.min-score=0.6` descarta lo que no tiene nada que ver, sin gastar en el modelo de chat.
2. El modelo decide si los fragmentos responden realmente a la pregunta.

Estos valores son de **este** modelo y **estos** documentos. Con otro modelo de embeddings, todas las puntuaciones
superaron 0,8 y el umbral de 0,6 no filtraba nada (apéndice C). No copies el número: repite la medición.

### Cuántos fragmentos

Empezamos con 3. Funcionó hasta que alguien preguntó dos cosas a la vez: *«¿cuándo son las clases y qué debo saber
antes?»*. Las respuestas estaban en secciones distintas, y una se quedó fuera. Con 5 se resolvió.

Más fragmentos significan más costo y más ruido. Súbelo cuando una pregunta concreta lo justifique.

## Generar con fuentes

```java
@RegisterAiService
@SystemMessage("""
        Respondes preguntas sobre JoeDayz Academy, en espanol y en dos frases como maximo.
        Usa solo la informacion incluida en el mensaje. Si responde solo una parte de la pregunta,
        contesta esa parte e indica que falta. Si no contiene nada de lo que se pregunta, di exactamente:
        "No tengo esa informacion. Escribe a soporte."
        """)
public interface AcademyExpert {
    Result<String> answer(@UserMessage String question);
}
```

Quarkus encuentra el `RetrievalAugmentor` y añade los fragmentos al mensaje. `Result` permite obtener, además de la
respuesta, el contenido recuperado:

```json
{
  "text": "Sí, puedes pagar en dos cuotas sin intereses...",
  "sources": ["preguntas-frecuentes.md", "reglamento.md"]
}
```

Sé preciso con lo que prometes: son los documentos **consultados**, no necesariamente los que usó en cada frase. Cuando
la respuesta es «no tengo esa información», el laboratorio devuelve la lista vacía, porque citar fuentes ahí confundiría.

Al ajustar el prompt encontramos otro caso: ante una pregunta doble con media respuesta, el modelo contestaba que no
sabía nada. Hubo que pedirle expresamente que respondiera la parte que sí conocía.

## Mejorar los resultados

En este orden, y **solo si las mediciones lo piden**:

1. **Mejores documentos.** Texto confuso o desactualizado da respuestas confusas o desactualizadas.
2. **Mejor división.**
3. **Filtros por metadatos:** por ejemplo, solo el reglamento vigente.
4. **Búsqueda híbrida:** combinar significado y palabras exactas. Ayuda con códigos como `IA-401`.
5. **Reranking:** recuperar muchos y ordenarlos con otro modelo más preciso.

Las tres últimas no están en el laboratorio.

## Seguridad

- **Permisos.** Si un documento es confidencial, fíltralo **al buscar**, según el usuario. No confíes en pedirle al
  modelo que no lo revele.
- **Los documentos también son entrada.** Uno subido por un usuario puede contener instrucciones para el modelo.
- **Datos personales.** Al borrar un documento, borra también sus fragmentos.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| `type "vector" does not exist` | Falta ejecutar `CREATE EXTENSION vector` |
| `expected 768 dimensions, not 1536` | La dimensión no corresponde al modelo |
| «No tengo esa información» y sí está | Revisa `/ask/matches`: umbral alto o división deficiente |
| Responde con datos antiguos | No se volvió a indexar |
| Resultados sin sentido tras cambiar de modelo | Hay vectores de dos modelos mezclados |

Dev Services activa la extensión por ti. En tu servidor debe hacerlo un administrador, una vez. Amazon RDS y Aurora la
incluyen.

## Resumen

- RAG busca en tus documentos y entrega al modelo solo lo relevante.
- Revisa la búsqueda antes de culpar al prompt.
- Ningún umbral separa perfectamente. Combínalo con el criterio del modelo.
- Mide con tus documentos y tus preguntas.
- Aplica los permisos al buscar.

## Preguntas de repaso

1. ¿Usarías RAG para saber cuántas vacantes quedan en un curso?
2. La respuesta es incorrecta. ¿Qué compruebas primero?
3. ¿Por qué cambiar el modelo de embeddings obliga a indexar de nuevo?
4. ¿Por qué no basta con subir `min-score` para evitar respuestas inventadas?
5. Un documento es solo para docentes. ¿Dónde aplicas esa regla?

## Laboratorio

Sigue la guía
[LAB 27: RAG con PostgreSQL y pgvector](<../27-ai-rag-pgvector-start/LAB 27 - RAG PGVECTOR.md>).

**Reto adicional:** agrega un documento propio, escribe cinco preguntas y completa una tabla de puntuaciones como la de
este capítulo.
