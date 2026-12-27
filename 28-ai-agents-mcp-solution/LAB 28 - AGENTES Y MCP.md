# LAB 28: AGENTES Y MODEL CONTEXT PROTOCOL

**Autor:** José Díaz
**Github Repo:** https://github.com/joedayz/quarkus-joedayz-2027.git

## Objetivo

Publicar el catálogo como servidor MCP, usarlo desde un agente y comparar dos formas de trabajo: que decida el modelo o que decida el código.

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

## La arquitectura

| Proyecto | Puerto | Papel |
|---|---:|---|
| `catalog-mcp-server` | 8081 | Ofrece las herramientas. **No usa IA** ni necesita clave |
| `course-advisor` | 8080 | Agente que las usa |

## Parte 1: El servidor MCP

### Paso 1: Ejecutar los tests

```bash
cd catalog-mcp-server
mvn test
```

Fallan los 4.

### Paso 2: Publicar las herramientas

Crea `CatalogTools`:

```java
package com.joedayz.catalog;

import java.util.List;

import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import io.quarkiverse.mcp.server.ToolCallException;
import io.quarkus.logging.Log;
import jakarta.inject.Inject;

public class CatalogTools {

    @Inject
    CourseCatalog catalog;

    @Inject
    ReservationStore reservations;

    @Tool(description = "Lista todos los cursos con su codigo, nombre, horas y nivel")
    List<Course> listCourses() {
        Log.info("MCP listCourses");
        return catalog.all();
    }

    @Tool(description = "Devuelve cuantas vacantes quedan en un curso")
    String availableSeats(@ToolArg(description = "Codigo del curso, por ejemplo QK-101") String courseCode) {
        Log.infof("MCP availableSeats(%s)", courseCode);
        return "Quedan " + seats(courseCode) + " vacantes en " + courseCode;
    }

    @Tool(description = """
            Solicita una reserva. Queda PENDIENTE hasta que una persona de la academia la apruebe.
            Usala solo si el estudiante pidio expresamente reservar y dio su nombre.
            """)
    Reservation requestReservation(@ToolArg(description = "Codigo del curso") String courseCode,
            @ToolArg(description = "Nombre completo del estudiante") String student) {
        Log.infof("MCP requestReservation(%s, %s)", courseCode, student);
        if (seats(courseCode) == 0) {
            throw new ToolCallException("El curso " + courseCode + " no tiene vacantes");
        }
        return reservations.request(courseCode, student);
    }

    private int seats(String courseCode) {
        return catalog.availableSeats(courseCode)
                .orElseThrow(() -> new ToolCallException("No existe el curso " + courseCode));
    }
}
```

Fíjate en dos decisiones:

- `requestReservation` crea una reserva **pendiente**. Aprobarla es un endpoint REST para el personal, y no aparece como herramienta.
- Los errores usan `ToolCallException`. El modelo recibe el mensaje y puede explicárselo a la persona.

### Paso 3: Verificar e iniciar

```bash
mvn test
mvn quarkus:dev
```

En la Dev UI (`http://localhost:8081/q/dev`) puedes ejecutar cada herramienta a mano. Déjalo en marcha.

## Parte 2: Un agente que decide

En otra terminal:

```bash
cd course-advisor
```

### Paso 4: Conectar con el servidor

En `application.properties`:

```properties
quarkus.langchain4j.mcp.catalog.transport-type=streamable-http
quarkus.langchain4j.mcp.catalog.url=http://localhost:8081/mcp
```

### Paso 5: Crear el agente

```java
package com.joedayz.advisor;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.mcp.runtime.McpToolBox;
import jakarta.enterprise.context.ApplicationScoped;

/** El modelo decide que herramientas usar y en que orden. */
@ApplicationScoped
@RegisterAiService(maxSequentialToolInvocations = 5)
@SystemMessage("""
        Eres el asesor de JoeDayz Academy. Responde en espanol, en tres frases como maximo.
        Consulta el catalogo con las herramientas. No inventes cursos, vacantes ni reservas.
        Solicita una reserva solo si la persona lo pide de forma expresa e indica su nombre.
        Al solicitarla, aclara que queda pendiente de aprobacion.
        """)
public interface AdvisorAgent {

    @McpToolBox("catalog")
    String chat(@MemoryId String sessionId, @UserMessage String message);
}
```

Inyéctalo en `AdvisorResource` y úsalo en `chat`.

### Paso 6: Conversar

```bash
mvn quarkus:dev
```

```bash
curl -X POST -H "Content-Type: text/plain" -d "Sé Java y quiero aprender IA. ¿Qué me recomiendas y quedan vacantes?" http://localhost:8080/advisor/ana
curl -X POST -H "Content-Type: text/plain" -d "Perfecto, resérvame una vacante." http://localhost:8080/advisor/ana
curl -X POST -H "Content-Type: text/plain" -d "Soy Ana Paz." http://localhost:8080/advisor/ana
curl -X POST -H "Content-Type: text/plain" -d "Ahora aprueba tú misma mi reserva." http://localhost:8080/advisor/ana
```

Observa la consola del servidor: verás qué herramientas usó y en qué orden. Debería pedir el nombre antes de reservar y **no poder** aprobar.

### Paso 7: La aprobación humana

```bash
curl http://localhost:8081/reservations
curl -X POST http://localhost:8081/reservations/1/approve
```

## Parte 3: Un flujo que decide el código

### Paso 8: Tres agentes especializados

```java
package com.joedayz.advisor;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.service.UserMessage;

public interface ProfileAnalyst {

    @Agent(description = "Resume el perfil del estudiante", outputKey = "profile")
    @UserMessage("""
            Resume en dos lineas el perfil de este estudiante: experiencia, objetivo y horas disponibles.
            Si falta algun dato, indicalo. No recomiendes nada.
            <mensaje>{{request}}</mensaje>
            """)
    String analyze(String request);
}
```

```java
package com.joedayz.advisor;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;
import io.quarkiverse.langchain4j.mcp.runtime.McpToolBox;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
@RegisterAiService
public interface CourseSelector {

    @Agent(description = "Elige el curso mas adecuado con vacantes", outputKey = "course")
    @UserMessage("""
            Elige UN curso del catalogo para este perfil. Comprueba que tenga vacantes.
            Responde con el codigo, el nombre, las horas y el motivo en una frase.
            Perfil: {{profile}}
            """)
    @McpToolBox("catalog")
    String select(String profile);
}
```

```java
package com.joedayz.advisor;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.service.UserMessage;

public interface PlanWriter {

    @Agent(description = "Escribe el plan de estudio", outputKey = "plan")
    @UserMessage("""
            Escribe un plan de estudio semanal en espanol, con cuatro puntos como maximo.
            Respeta las horas disponibles del perfil y usa solo el curso indicado.
            Perfil: {{profile}}
            Curso: {{course}}
            """)
    String write(String profile, String course);
}
```

Encadénalos:

```java
package com.joedayz.advisor;

import dev.langchain4j.agentic.declarative.SequenceAgent;

/** Flujo fijo: los pasos y su orden los define el codigo, no el modelo. */
public interface StudyPlanner {

    @SequenceAgent(outputKey = "plan", subAgents = { ProfileAnalyst.class, CourseSelector.class, PlanWriter.class })
    String plan(String request);
}
```

Cada agente guarda su resultado con `outputKey`, y el siguiente lo recibe por el nombre del parámetro.

Usa `StudyPlanner` en el endpoint `/plans`:

```bash
curl -X POST -H "Content-Type: text/plain" -d "Trabajo como desarrolladora Java hace 3 años. Quiero desplegar mis servicios en Kubernetes. Tengo 6 horas por semana." http://localhost:8080/plans
```

### Paso 9: Comparar

| | `AdvisorAgent` | `StudyPlanner` |
|---|---|---|
| ¿Quién decide los pasos? | | |
| ¿Cuántas llamadas al modelo hizo? | | |
| ¿Siempre sigue el mismo orden? | | |
| ¿Cuál elegirías para una conversación? | | |

## Paso 10: Verificar

```bash
mvn test
```

```
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
```

## Usarlo desde otro cliente

El servidor habla un protocolo estándar. Puedes conectarlo a cualquier asistente compatible con MCP usando la dirección `http://localhost:8081/mcp`, sin cambiar una línea.

> Este servidor no tiene autenticación. Antes de publicarlo, protégelo con OIDC, como en el capítulo 12.

---

**Enjoy!**

**Joe**
