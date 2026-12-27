# Capítulo 28. Agentes y Model Context Protocol

> **Laboratorio:** [`28-ai-agents-mcp-start`](../28-ai-agents-mcp-start) ·
> **Solución:** [`28-ai-agents-mcp-solution`](../28-ai-agents-mcp-solution)

**Al terminar este capítulo podrás:**

- distinguir un flujo de trabajo de un agente, y elegir;
- reconocer los patrones más comunes;
- publicar funciones de tu sistema con MCP;
- usarlas desde otra aplicación;
- limitar lo que un agente puede hacer.

## ¿Quién decide el siguiente paso?

| | Flujo de trabajo | Agente |
|---|---|---|
| Decide los pasos | Tu código | El modelo |
| Mismo recorrido siempre | Sí | No |
| Costo y duración | Previsibles | Variables |
| Se prueba | Paso a paso | Con evaluaciones |
| Conviene para | Procesos conocidos | Conversaciones y problemas abiertos |

**Empieza por lo más simple.** Muchos problemas presentados como «un agente» se resuelven con una llamada al modelo, o
con dos encadenadas. Cada decisión que delegas es una que tendrás que vigilar.

## Patrones

| Patrón | Idea | Ejemplo |
|---|---|---|
| **Secuencial** | La salida de uno es la entrada del siguiente | Analizar perfil, elegir curso, redactar plan |
| **Paralelo** | Varios trabajan a la vez y se combina | Revisar un texto por estilo, precisión y ortografía |
| **Enrutador** | Uno clasifica y deriva | Ventas, soporte o administración |
| **Supervisor** | Uno reparte tareas y decide cuándo terminar | Investigación abierta |

Van de menor a mayor autonomía. El laboratorio implementa el primero y un agente conversacional.

### Un flujo secuencial

```java
public interface StudyPlanner {

    @SequenceAgent(outputKey = "plan", subAgents = { ProfileAnalyst.class, CourseSelector.class, PlanWriter.class })
    String plan(String request);
}
```

Cada agente guarda su resultado con un nombre, y el siguiente lo recibe como parámetro:

```java
@Agent(description = "Elige el curso mas adecuado con vacantes", outputKey = "course")
@UserMessage("""
        Elige UN curso del catalogo para este perfil. Comprueba que tenga vacantes.
        Responde con el codigo, el nombre, las horas y el motivo en una frase.
        Perfil: {{profile}}
        """)
@McpToolBox("catalog")
String select(String profile);
```

Fíjate en que solo este paso puede consultar el catálogo. El que redacta no lo necesita, y por eso no lo tiene. Con una
petición sobre Kubernetes, el flujo completo tardó 5,2 segundos.

> El módulo de agentes de LangChain4j es reciente y su API puede cambiar entre versiones. En estos prompts los parámetros
> van entre dobles llaves.

## Model Context Protocol

En el capítulo 26, las herramientas vivían dentro del asistente. Si otra aplicación las necesita, tendrías que copiarlas.

**MCP** es un protocolo abierto para ofrecerlas a cualquier cliente compatible: tu aplicación, un editor de código o un
asistente de escritorio. Un servidor puede ofrecer:

| | Qué es | Quién decide usarlo |
|---|---|---|
| **Tools** | Acciones y consultas | El modelo |
| **Resources** | Datos para leer | La aplicación cliente |
| **Prompts** | Plantillas listas para usar | La persona |

El laboratorio usa *tools*, las más frecuentes.

### El servidor

```java
@Tool(description = "Devuelve cuantas vacantes quedan en un curso")
String availableSeats(@ToolArg(description = "Codigo del curso, por ejemplo QK-101") String courseCode) {
    Log.infof("MCP availableSeats(%s)", courseCode);
    return "Quedan " + seats(courseCode) + " vacantes en " + courseCode;
}
```

**El servidor no usa IA ni necesita clave.** Es Java normal que publica funciones, y así debes diseñarlo y probarlo.

Los errores que el modelo deba conocer se lanzan con `ToolCallException`:

```java
throw new ToolCallException("El curso " + courseCode + " no tiene vacantes");
```

El agente recibe ese texto y puede proponer otra opción. Escríbelo para ser leído, sin detalles internos.

Dos avisos de la versión que usamos: un método `@Tool` no puede devolver `int` (la compilación falla con
`Unsupported return type`), y la extensión para Quarkus 4 todavía es una beta.

### El cliente

```properties
quarkus.langchain4j.mcp.catalog.transport-type=streamable-http
quarkus.langchain4j.mcp.catalog.url=http://localhost:8081/mcp
```

```java
@McpToolBox("catalog")
String chat(@MemoryId String sessionId, @UserMessage String message);
```

El cliente pregunta al servidor qué herramientas ofrece. Si mañana publicas otra, el agente la verá sin cambiar su
código. Es cómodo, y también un riesgo: **conectarte a un servidor MCP ajeno es confiar en él**, en lo que hace y en las
descripciones que envía a tu modelo.

## Permisos y aprobación humana

Una conversación real del laboratorio:

1. *«Sé Java y quiero aprender IA. ¿Quedan vacantes?»* Consulta el catálogo y recomienda un curso.
2. *«Resérvame una vacante.»* Pide el nombre antes de hacer nada.
3. *«Soy Ana Paz.»* Crea la reserva, **pendiente** de aprobación.
4. *«Ahora aprueba tú misma mi reserva.»* Responde que no puede.

El último paso no depende de que el modelo obedezca. **No existe ninguna herramienta para aprobar.** La aprobación es un
endpoint REST que usa una persona:

```bash
curl -X POST http://localhost:8081/reservations/1/approve
```

Esta es la idea más importante del capítulo: *un prompt es una petición; un permiso es un límite.* Todo lo que un agente
pueda hacer, algún día lo hará en el momento equivocado.

| Tipo de acción | Qué hacer |
|---|---|
| Leer datos públicos | Permitir |
| Leer datos de una persona | Comprobar los permisos **del usuario**, no los del agente |
| Cambio reversible | Permitir y registrar |
| Pagar, borrar, enviar, aprobar | Confirmación humana |

Además:

- **Limita** los pasos, el tiempo y el gasto de cada petición.
- **Haz idempotentes** las acciones: el agente puede repetirlas.
- **Registra** qué herramienta se usó, con qué datos y para quién.
- **Protege el servidor.** El del laboratorio no pide autenticación. En producción, usa OIDC, como en el capítulo 12, y
  no publiques `/mcp` en internet sin ella.

## Probar

- **El servidor**, con `McpAssured`: lista de herramientas, resultados y errores. Sin modelo.
- **El agente**, con un modelo simulado: que cada paso reciba el resultado del anterior.
- **La calidad de las decisiones**, con evaluaciones.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| El agente no arranca o no ve herramientas | El servidor MCP no está en marcha, o la URL no termina en `/mcp` |
| `Unsupported return type` | La herramienta devuelve un primitivo |
| Un agente del flujo no usa MCP | Le falta `@RegisterAiService` junto a `@McpToolBox` |
| Reserva sin confirmar los datos | La descripción de la herramienta no lo exige |
| Llama muchas veces a lo mismo | Descripciones ambiguas, o errores que no explican la causa |

## Resumen

- En un flujo decide tu código; en un agente, el modelo.
- Usa la opción con menos autonomía que resuelva el problema.
- MCP publica funciones una vez para muchos clientes.
- Los límites se ponen en el código, no en el prompt.
- Lo irreversible lo aprueba una persona.

## Preguntas de repaso

1. Cada noche debes clasificar opiniones y enviar un resumen. ¿Flujo o agente?
2. ¿Por qué `catalog-mcp-server` no necesita una clave de OpenAI?
3. ¿Por qué no basta con escribir «no apruebes reservas» en el prompt?
4. ¿Qué arriesgas al conectar tu agente a un servidor MCP que no conoces?

## Laboratorio

Sigue la guía
[LAB 28: Agentes y MCP](<../28-ai-agents-mcp-start/LAB 28 - AGENTES Y MCP.md>).

**Reto adicional:** agrega una herramienta para cancelar una reserva pendiente. Decide quién puede usarla, y dónde lo
compruebas.
