# Capítulo 18. Logging

> **Laboratorio:** [`18-monitor-logging-start`](../18-monitor-logging-start) ·
> **Solución:** [`18-monitor-logging-solution`](../18-monitor-logging-solution)

**Al terminar este capítulo podrás:**

- explicar qué aporta cada pilar de la observabilidad;
- elegir el nivel adecuado para cada mensaje;
- configurar categorías, formatos y destinos;
- producir logs estructurados y centralizarlos;
- evitar que los logs filtren datos sensibles.

## Los tres pilares

Un servicio en producción es una caja cerrada. La **observabilidad** es la capacidad de entender qué ocurre dentro a
partir de lo que emite.

| Pilar | Responde | Ejemplo |
|---|---|---|
| Métricas | ¿Hay un problema? | El 5 % de las peticiones falla |
| Trazas | ¿Dónde está? | La demora viene de `speakers` |
| Logs | ¿Qué pasó exactamente? | `Expense not found: none` |

Se usan en ese orden: una métrica avisa, una traza localiza y un log explica.

## Escribir un log

```java
import io.quarkus.logging.Log;

Log.debugf("Getting expense %s", name);
Log.error("No se pudo guardar el gasto", exception);
```

`Log` no necesita declaración: Quarkus asigna el nombre de la clase al compilar.

Dos detalles importantes. Con `debugf`, el texto solo se construye si el nivel está activo. Y la excepción se pasa como
**argumento**: si la concatenas al mensaje, pierdes la traza de la pila.

### Los niveles

| Nivel | Cuándo | Ejemplo |
|---|---|---|
| `ERROR` | Algo falló y alguien debe mirarlo | No se pudo cobrar un pedido |
| `WARN` | Anómalo, pero el servicio siguió | Se usó el fallback |
| `INFO` | Hechos importantes del negocio | Pedido creado |
| `DEBUG` | Detalle para desarrollar | Valores intermedios |
| `TRACE` | Detalle extremo | Cada paso de un algoritmo |

Un recurso que no existe **no** es un `ERROR` del sistema: es una respuesta normal a una petición equivocada. Si cada 404
genera un error, nadie prestará atención a los de verdad. El laboratorio usa `ERROR` en ese caso para practicar; piensa
qué nivel elegirías tú.

## Configurar

```properties
quarkus.log.level=INFO
quarkus.log.category."com.joedayz.training.expense".level=DEBUG
```

La primera línea fija el nivel general. La segunda, el de un paquete. Es la forma correcta de investigar un problema:
activar `DEBUG` en todo el sistema produce miles de líneas de las bibliotecas y esconde lo que buscas.

El nivel se puede cambiar al arrancar, sin recompilar:

```bash
QUARKUS_LOG_LEVEL=DEBUG java -jar target/quarkus-app/quarkus-run.jar
```

> Hay un límite: `quarkus.log.min-level` se fija al compilar y vale `DEBUG`. Para usar `TRACE` hay que bajarlo antes.

### A un archivo

```properties
%dev.quarkus.log.file.enabled=true
%dev.quarkus.log.file.path=${user.home}/DO378/monitor-logging/dev.logs
%dev.quarkus.log.file.format=%d %-5p [%F] %m%n
```

Es útil en tu equipo. En contenedores, **escribe en la consola**: el contenedor es desechable y su disco también. La
plataforma recoge la salida estándar.

## Logs estructurados

Una línea de texto es cómoda para una persona. Para buscar entre millones hacen falta campos:

```json
{
  "timestamp": "2026-12-27T16:30:06.876-05:00",
  "level": "ERROR",
  "loggerName": "com.joedayz.training.ExpensesResource",
  "message": "Expense not found: none",
  "mdc": { "traceId": "c0b3aa82caf16f522386459f5290a494" }
}
```

Con la extensión `quarkus-logging-json`, el formato es JSON. Lo habitual es usarlo en producción y mantener texto en
desarrollo:

```properties
%dev.quarkus.log.console.json.enabled=false
%test.quarkus.log.console.json.enabled=false
```

### Datos de contexto

El **MDC** añade información a todos los mensajes de una petición sin repetirla en cada llamada:

```java
MDC.put("orderId", order.id);
```

Si usas OpenTelemetry, Quarkus agrega `traceId` y `spanId`. Es el dato más valioso del log: permite reunir lo que
escribieron cinco servicios sobre la misma petición.

## Centralizar

Con veinte pods, entrar en cada uno no es viable. Se envían a un sistema común:

| Opción | Componentes |
|---|---|
| Pila EFK, la del laboratorio | Fluentd, Elasticsearch y Kibana |
| Grafana | Loki y Alloy |
| AWS | CloudWatch Logs y Logs Insights |

En AWS, ECS envía la salida a CloudWatch con el driver `awslogs`, sin cambiar tu código. Como los registros son JSON,
puedes consultarlos por campos:

```text
fields @timestamp, message
| filter level = "ERROR"
| sort @timestamp desc
| limit 20
```

Define siempre un **período de retención**. Por defecto, CloudWatch conserva los logs para siempre, y los cobra.

## Lo que nunca se escribe

- Contraseñas, tokens y claves.
- Números de tarjeta y documentos de identidad.
- Cuerpos completos de peticiones con datos personales.

Los logs se copian, se conservan durante meses y los lee mucha gente. Ten cuidado también con el **log injection**: si
escribes texto del usuario con saltos de línea, puede simular entradas falsas. El formato JSON lo evita, porque los
escapa.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| `DEBUG` está activo y no aparece nada | La categoría no coincide con el paquete |
| `TRACE` no funciona | Falta bajar `quarkus.log.min-level` |
| La excepción aparece sin la pila | Se concatenó en lugar de pasarla como argumento |
| Los logs desaparecen al reiniciar | Se escriben en el disco del contenedor |
| La factura de CloudWatch crece | Sin retención, o `DEBUG` en producción |

## Resumen

- Métricas para detectar, trazas para localizar, logs para explicar.
- `ERROR` es para lo que exige atención.
- Activa `DEBUG` por paquete, no en general.
- En contenedores: consola, JSON y un sistema central.
- Un log puede ser una fuga de datos.

## Preguntas de repaso

1. ¿Qué nivel usarías cuando un usuario escribe mal su contraseña? ¿Y si falla la conexión con la base de datos?
2. ¿Por qué no conviene escribir en un archivo dentro de un contenedor?
3. ¿Qué aporta `traceId` en un log?
4. ¿Qué problema hay en `Log.info("Login de " + user + " con " + password)`?

## Laboratorio

Sigue la guía
[LAB 21: Monitoring Logging](../18-monitor-logging-start/expenses/LAB-21-QUARKUS-MONITORING-LOGGING.md).

**Reto adicional:** agrega `quarkus-logging-json` y compara la misma línea en modo dev y con el artefacto empaquetado.
