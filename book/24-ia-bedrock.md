# Capítulo 24. IA generativa con Amazon Bedrock

> **Laboratorio:** [`24-aws-genai-bedrock-start`](../24-aws-genai-bedrock-start) ·
> **Solución:** [`24-aws-genai-bedrock-solution`](../24-aws-genai-bedrock-solution)

**Al terminar este capítulo podrás:**

- explicar qué hace un modelo de lenguaje y por qué a veces inventa;
- escribir prompts que den resultados estables;
- llamar a un modelo en Amazon Bedrock desde Quarkus;
- estimar el costo y proteger credenciales y datos;
- decidir entre un modelo en la nube y uno local.

## Qué es un LLM

Un *Large Language Model* recibe un texto y predice cómo continúa, fragmento a fragmento. Eso es todo, y explica casi
todo lo demás:

- **No consulta una base de datos.** Genera lo más probable. Si lo más probable es falso, lo dirá con la misma seguridad.
- **No recuerda.** Cada llamada empieza de cero. La memoria la pone tu aplicación, reenviando la conversación.
- **No conoce tu negocio** ni lo que ocurrió después de su entrenamiento. Tienes que darle esos datos.

Para un servicio Java, un modelo es **una dependencia remota**: lenta, de pago y que puede fallar. Con una diferencia
importante: la misma entrada puede dar salidas distintas.

### Tokens

El modelo no lee palabras, sino *tokens*: trozos de texto. Se cobra por tokens de entrada y de salida, así que conviene
tener una idea del tamaño:

| Texto enviado | Tokens de entrada |
|---|---:|
| `Hola` | 7 |
| `Cloud-native microservices with Quarkus` | 14 |
| `Microservicios cloud-native con Quarkus` | 15 |

*Medido con `gpt-5.4-mini`. Incluye unos pocos tokens que se añaden a cada mensaje.*

### Ventana de contexto

Es el máximo de tokens que el modelo puede considerar a la vez: instrucciones, conversación, datos y respuesta. Que
quepa mucho no significa que convenga llenarla. Cada token se paga en **cada** llamada, y entre mucho texto irrelevante
es más fácil perder el dato importante.

### Temperatura

Controla cuánta variedad se permite al elegir cada token. Pedimos tres veces *«un lema de cinco palabras para un curso
de Quarkus»*:

| Temperatura 0 | Temperatura 1,5 |
|---|---|
| Quarkus: rápido, moderno, eficiente, escalable, productivo | Domina Quarkus, desarrolla más rápido. |
| Quarkus: rápido, ligero, moderno, productivo. | Quarkus: desarrollo rápido, nativo, escalable. |
| Quarkus: rápido, moderno, eficiente, escalable, productivo | Desarrolla aplicaciones modernas con Quarkus rápido |

Mira la columna izquierda: **con temperatura 0 tampoco salió siempre lo mismo**. Reduce la variación, no la elimina.
Usa valores bajos para datos y clasificación, y altos para ideas. No todos los modelos permiten cambiarla.

## Diseñar un prompt

Compara:

> Responde sobre los horarios.

con el del laboratorio:

```java
private static final String SYSTEM_PROMPT = """
        Eres un asistente de consulta de horarios de la carrera de Ingeniería de Software \
        de JoeDayz Academy. \
        Responde de forma clara, amigable y concisa. \
        Responde SOLO con base en los datos de horarios proporcionados. \
        Si la información solicitada no está en los datos, indica que no tienes esa información. \
        Formatea las respuestas de manera legible usando listas cuando sea apropiado.""";
```

Contiene lo que un buen prompt necesita:

| Elemento | En el ejemplo |
|---|---|
| **Papel y alcance** | Asistente de horarios |
| **Forma** | Clara, concisa, con listas |
| **Fuente** | Solo los datos proporcionados |
| **Salida ante la duda** | Decir que no se tiene la información |

El último es el que más se olvida. Si no ofreces una forma de decir «no lo sé», el modelo tenderá a completar.

Tres consejos más:

1. **Separa instrucciones y datos.** El laboratorio usa títulos: `## Datos de horarios disponibles` y
   `## Pregunta del estudiante`.
2. **Muestra un ejemplo** cuando el formato importe.
3. **Trata el prompt como código:** versiónalo, revísalo y pruébalo. En el capítulo 29 verás cómo.

## Llamar al modelo

Amazon Bedrock ofrece modelos de varios proveedores con una misma API de AWS, su autenticación y su facturación.
La extensión de Quarkus inyecta el cliente:

```properties
quarkus.bedrockruntime.aws.region=us-east-1
quarkus.bedrockruntime.aws.credentials.type=default
bedrock.model-id=anthropic.claude-3-haiku-20240307-v1:0
```

```java
InvokeModelRequest invokeRequest = InvokeModelRequest.builder()
        .modelId(modelId)
        .contentType("application/json")
        .accept("application/json")
        .body(SdkBytes.fromUtf8String(requestJson))
        .build();

InvokeModelResponse response = bedrockClient.invokeModel(invokeRequest);
```

El recorrido completo es: consultar los horarios en la base de datos, ponerlos en el prompt junto a la pregunta, llamar
al modelo y extraer el texto del JSON de respuesta.

> Los identificadores de modelo caducan y su disponibilidad depende de la región y de tu cuenta. Antes de la clase,
> comprueba en la consola de Bedrock que el modelo configurado sigue disponible.

### Lo que deberías notar

El código funciona, pero mira cuánto es ajeno a tu negocio: construir el JSON, conocer el formato de un proveedor y
recorrer la respuesta. Cambiar de modelo obliga a reescribirlo. Hacerlo a mano **una vez** enseña qué ocurre por debajo.
En el capítulo 26 dejarás que LangChain4j se encargue.

También hay una debilidad: el servicio captura cualquier excepción y devuelve su mensaje como respuesta, con estado 200.
Para quien lo llama, un error parece una respuesta válida, y puede mostrar detalles internos. En un servicio real,
regístralo y responde con un error, como en el capítulo 2, o con un *fallback*, como en el 15.

## Costos, latencia, privacidad y credenciales

**Costo.** Se calcula así:

$$costo = tokens_{entrada} \times precio_{entrada} + tokens_{salida} \times precio_{salida}$$

El precio de salida suele ser mayor. Consulta la tarifa vigente de tu proveedor, y recuerda que en este laboratorio
**todos** los horarios viajan en cada pregunta. Con diez cursos no importa; con diez mil, no cabrían. Esa es la razón de
ser de RAG, en el capítulo 27.

**Latencia.** Hablamos de segundos, no de milisegundos. Define un tiempo límite y considera mostrar la respuesta poco a
poco.

**Privacidad.** Lo que envías sale de tu sistema. Revisa las condiciones del proveedor sobre retención y uso de datos, y
envía solo lo necesario. Un DNI rara vez hace falta para responder una pregunta.

**Credenciales.** Nunca en el código ni en `application.properties`. En AWS, usa un rol de IAM con permiso para invocar
solo los modelos necesarios. Las claves que llegan a un repositorio público se encuentran y se usan en poco tiempo.

## Modelos locales

Con [Ollama](https://ollama.com) puedes ejecutar modelos abiertos en tu equipo.

| | Nube | Local |
|---|---|---|
| Costo por uso | Sí | No, pero pagas el equipo |
| Los datos salen de tu red | Sí | No |
| Calidad | Mayor | Depende del tamaño que admita tu equipo |
| Velocidad | 1 a 5 s en nuestras pruebas | 19 a 43 s con un modelo pequeño en un portátil |
| Sin internet | No | Sí |

Son útiles para aprender, para trabajar sin conexión y con datos que no pueden salir. Pero **no desarrolles con un
modelo y publiques con otro sin evaluarlo**: responden de forma distinta. El apéndice C explica cómo usarlos en los
laboratorios, y qué falló al probarlos.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| `AccessDeniedException` | Falta el permiso de IAM o el acceso al modelo |
| `ValidationException` | El modelo no existe en la región, o el JSON no tiene su formato |
| `Unable to load credentials` | No hay credenciales en el entorno |
| La respuesta se corta | Se alcanzó `max_tokens` |
| Responde con datos inventados | El prompt no limita la fuente ni ofrece una salida |

## Resumen

- Un LLM predice texto. No consulta, no recuerda y no conoce tu negocio.
- Se paga por tokens, de entrada y de salida.
- La temperatura 0 reduce la variación, no la elimina.
- Un buen prompt define alcance, fuente, forma y qué hacer ante la duda.
- Para tu servicio es una dependencia remota más: tiempo límite, errores y credenciales seguras.

## Preguntas de repaso

1. El modelo da una respuesta falsa con total seguridad. ¿Es un fallo del servicio?
2. ¿Por qué el asistente de horarios no recuerda la pregunta anterior?
3. ¿Qué problema tendría este diseño con 10 000 cursos?
4. ¿Por qué es mala idea devolver el mensaje de la excepción con estado 200?

## Laboratorio

Sigue la guía
[LAB 24: AWS GenAI Bedrock](<../24-aws-genai-bedrock-start/LAB 24 - AWS GENAI BEDROCK.md>). Necesitas una cuenta de AWS
con acceso a Bedrock. Si no la tienes, lee la solución y continúa con el capítulo 26.

**Reto adicional:** corrige el manejo de errores para que un fallo de Bedrock devuelva 503 sin detalles internos.
