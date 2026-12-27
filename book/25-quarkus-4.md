# Capítulo 25. De Quarkus 3 a Quarkus 4

> **Proyecto:** [`25-whats-new-quarkus`](../25-whats-new-quarkus)

Este capítulo cuenta una migración real: la de los laboratorios de este libro, **76 proyectos** que pasaron de Quarkus
3.40 y Java 21 a Quarkus 4.0.2.1 y Java 25.

**Al terminar podrás:**

- valorar el alcance de una migración antes de empezarla;
- usar `quarkus update` y saber qué no cubre;
- detectar los fallos que no aparecen en los tests;
- conocer las novedades principales de Quarkus 4.

## Qué cambia

| Componente | Quarkus 3.40 | Quarkus 4 |
|---|---|---|
| Java mínimo | 17 | 21, y se recomienda 25 |
| Red | Vert.x 4 | Vert.x 5 y Netty 4.2 |
| JSON | Jackson 2 | Jackson 3 |
| Persistencia | Hibernate ORM 7 | Hibernate ORM 8 y Jakarta Persistence 4.0 |
| Imágenes | UBI 9 | UBI 10 |
| PostgreSQL mínimo asumido | Versiones anteriores a la 16 | 16 |

## Un método en cinco pasos

### 1. Medir el punto de partida

Antes de tocar nada, compila y ejecuta **todos** los tests con la versión actual. En nuestro caso, 27 de los 76 proyectos
ya fallaban. Sin ese dato, habríamos culpado a Quarkus 4 de errores antiguos.

### 2. Probar con pocos proyectos

Elige los que usen más extensiones. Un piloto con los tres más sencillos solo demuestra que lo sencillo funciona.

### 3. Usar la herramienta oficial

```bash
mvn io.quarkus.platform:quarkus-maven-plugin:4.0.2.1:update -Drewrite=true
```

Aplica recetas que modifican el `pom.xml`, los `import` y la configuración:

| Antes | Después |
|---|---|
| `quarkus-junit5` | `quarkus-junit` |
| `quarkus.hibernate-orm.database.generation` | `quarkus.hibernate-orm.schema-management.strategy` |
| `com.fasterxml.jackson.databind.*` | `tools.jackson.databind.*` |
| `jsonNode.asText()` | `jsonNode.asString()` |

### 4. Completar lo que falta

La herramienta **no** cambió:

- la versión de Java del proyecto;
- los `Dockerfile` ni las imágenes de base de datos;
- las propiedades con prefijo de perfil, como `%dev.quarkus.log.file.enable`;
- la documentación;
- los proyectos que no compilaban.

### 5. Comparar con el punto de partida

No basta con que un test falle igual que antes: debe fallar **por el mismo motivo**.

## Lo que los tests no vieron

Con todos los tests en verde, ejecutar los servicios reveló varios fallos. Los tres primeros los causó la migración:

| Fallo | Por qué los tests no lo detectaron |
|---|---|
| Las trazas dejaron de llegar a Jaeger | OTLP pasó de gRPC a HTTP; nadie comprobaba la llegada |
| El ejecutable nativo no arrancaba | La imagen base era más antigua que la del compilador |
| Una propiedad dejó de tener efecto | Quarkus la ignora y solo avisa en el log |
| Un listado reactivo devolvía 500 | Ya fallaba antes; ningún test lo llamaba |
| Un fallback ocultaba un error de base de datos | La respuesta era correcta; los datos, no |

La lección vale para cualquier actualización: **ejecuta la aplicación, llama a cada endpoint y lee los avisos del
arranque**. Busca en especial:

```text
WARN  Unrecognized configuration property quarkus.swagger-ui.enable ... it will be ignored
```

## Novedades

### Quarkus Data

Reúne la sencillez de Panache y los repositorios de Jakarta Data, con consultas que se comprueban al compilar. Admite
entidades gestionadas y sin estado, bloqueantes y reactivas. Panache sigue disponible: no hay prisa por migrar.

### Virtual threads para toda la aplicación

```properties
quarkus.rest.blocking.signatures.execution.mode=virtual-thread
```

Lo viste en el capítulo 23.

### HTTP/3

La extensión `quarkus-http3` lo ofrece de forma opcional, para el servidor y para REST Client. Usa QUIC, sobre UDP, y
mejora sobre todo las conexiones móviles e inestables. Comprueba que tu balanceador y tu cortafuegos permitan UDP.

### Observation API

`@Observed` genera métricas y trazas con una sola anotación, tanto con Micrometer como con OpenTelemetry. La Dev UI
incluye además un panel de observabilidad que no necesita configuración.

### Agentes de IA para programar

Quarkus Agent MCP permite que un asistente de programación inicie la aplicación, lea sus logs y consulte la documentación
de la versión que usas. El protocolo MCP es el tema del capítulo 28.

## El proyecto de ejemplo

`25-whats-new-quarkus` reúne tres demostraciones:

- **Caché de segundo nivel con límite por peso.** Limitar por número de elementos trata igual un curso de 1 KB y uno de
  1 MB. Un `Weigher` calcula cuánto ocupa cada uno, y el límite pasa a ser de memoria.
- **Un servidor MCP** que expone el catálogo de cursos.
- **LangChain4j con Amazon Bedrock**, primer contacto con lo que desarrollarás en el capítulo 26.

## ¿Cuándo actualizar?

| Situación | Recomendación |
|---|---|
| Proyecto nuevo | Quarkus 4 |
| En Quarkus 3, activo y con buenos tests | Planifica la migración |
| En Quarkus 3 LTS y sin cambios previstos | Espera, y vigila el fin del soporte |
| Dependes de una extensión sin versión compatible | Espera a que exista |

Atiende siempre a los parches de seguridad. La 4.0.2.1 se publicó de urgencia por dos vulnerabilidades críticas que
permitían saltarse la autorización por ruta.

## Resumen

- Mide antes de cambiar.
- La herramienta oficial hace la mayor parte, no todo.
- Que los tests pasen es necesario, no suficiente.
- Lee los avisos del arranque.

## Preguntas de repaso

1. ¿Por qué hay que ejecutar los tests **antes** de migrar?
2. ¿Qué revisarías a mano después de `quarkus update`?
3. Tras actualizar, todo está en verde. ¿Qué tres comprobaciones harías antes de desplegar?
4. ¿Por qué una propiedad obsoleta puede ser más peligrosa que un error de compilación?

## Práctica

Ejecuta el proyecto con su [README](../25-whats-new-quarkus/README.md).

**Reto adicional:** toma un proyecto tuyo en Quarkus 3 y aplica los cinco pasos. Anota lo que la herramienta no resolvió.
