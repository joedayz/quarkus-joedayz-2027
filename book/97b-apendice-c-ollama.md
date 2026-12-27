# Apéndice C. Usar Ollama en lugar de OpenAI

Los laboratorios 26 a 29 están escritos y probados con **OpenAI**, que es la opción recomendada. Este apéndice es para
quien no tenga una clave, o no pueda enviar datos fuera de su equipo.

## Preparar

Instala Ollama desde [ollama.com](https://ollama.com) y descarga los modelos:

```bash
ollama serve
ollama pull qwen3:4b           # conversación, 2,5 GB
ollama pull nomic-embed-text   # embeddings, solo para el laboratorio 27
```

Elige un modelo de conversación que admita *tools*. No todos lo hacen.

> **Inicia Ollama antes que Quarkus.** Si no está en marcha, Dev Services descargará por su cuenta una imagen de casi
> 4 GB y el modelo configurado.

## Cambiar la configuración

En `pom.xml`, sustituye `quarkus-langchain4j-openai` por `quarkus-langchain4j-ollama`. En `application.properties`,
sustituye las propiedades de `openai`:

```properties
quarkus.langchain4j.ollama.chat-model.model-name=qwen3:4b
quarkus.langchain4j.ollama.chat-model.temperature=0.2
quarkus.langchain4j.ollama.timeout=120s
```

El código Java no cambia. Para el laboratorio 27, además:

```properties
quarkus.langchain4j.ollama.embedding-model.model-name=nomic-embed-text
quarkus.langchain4j.pgvector.dimension=768
```

y cambia también `DIMENSION` a 768 en `WordCountEmbeddingModel`, que usan los tests.

## Qué esperar

Probamos los laboratorios 26 y 27 con `qwen3:4b` en un portátil con 24 GB de memoria. Los laboratorios 28 y 29 no se han
probado con Ollama.

| | OpenAI `gpt-5.4-mini` | Ollama `qwen3:4b` |
|---|---|---|
| Tiempo de respuesta | 1 a 5 s | 19 a 43 s |
| Usa las herramientas | Sí | Sí |
| Recuerda la conversación | Sí | Sí |
| Salida estructurada | Completa | `sentiment` llegó `null`, y el resumen ignoró «una sola frase» |
| RAG: costo y cuotas | Responde ambas | Respondió las cuotas y no el costo |
| RAG: sin respuesta | Lo reconoce | Lo reconoce |

Y las puntuaciones de la búsqueda cambian por completo:

| Pregunta | `text-embedding-3-small` | `nomic-embed-text` |
|---|---:|---:|
| ¿Me devuelven el dinero...? | 0,807 | 0,836 |
| ¿Tienen estacionamiento? (sin respuesta) | 0,691 | 0,833 |
| ¿Qué laptop me recomiendan? | 0,673 | 0,815 |
| ¿Quién ganó el mundial? (ajena) | 0,582 | 0,807 |

Con el segundo, `rag.min-score=0.6` no descarta nada. Es la mejor demostración de que un umbral no se copia de un modelo
a otro.
