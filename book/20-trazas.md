# Capítulo 20. Trazas distribuidas

> **Laboratorio:** [`20-monitor-trace-start`](../20-monitor-trace-start) ·
> **Solución:** [`20-monitor-trace-solution`](../20-monitor-trace-solution)

**Al terminar este capítulo podrás:**

- leer una traza y encontrar dónde se va el tiempo;
- explicar cómo viaja el contexto entre servicios;
- configurar OpenTelemetry en Quarkus 4;
- decidir cuánto muestrear.

## Una petición, trece pasos

El laboratorio resuelve ecuaciones con tres servicios: `solver` interpreta, `adder` suma y `multiplier` multiplica. Pides
`5*4+3` y recibes `23.0` en medio segundo. ¿En qué se fue ese tiempo?

Los logs de cada servicio cuentan su parte, mezclada con la de otras peticiones. Una **traza** reconstruye el recorrido
completo:

```text
solver      GET /solver/{equation}                 441,9 ms
  solver      GET /adder/{lhs}/{rhs}                 361,0 ms
    adder       GET /adder/{lhs}/{rhs}                 304,6 ms
      adder       GET /solver/{equation}                 205,8 ms
        solver      GET /solver/{equation}                 197,7 ms
          solver      GET /multiplier/{lhs}/{rhs}            188,5 ms
            multiplier  GET /multiplier/{lhs}/{rhs}            118,8 ms
              ...
      adder       GET /solver/{equation}                   2,0 ms
        solver      GET /solver/{equation}                   0,7 ms
```

Una petición del usuario produjo **13 pasos en tres servicios**. Verlo así responde preguntas que de otro modo exigirían
horas: qué se llamó, en qué orden, cuánto tardó cada parte.

### Vocabulario

- **Traza:** el recorrido completo de una petición. Tiene un `traceId`.
- **Span:** un paso, con su inicio, su duración y sus atributos. Tiene un `spanId`.
- **Span padre:** el paso que originó a otro. Así se forma el árbol.

### Cómo leerla

Busca primero el span más largo **cuyos hijos no explican su duración**. Ahí está el trabajo propio. En el ejemplo, cada
petición cliente envuelve a la del servidor, y la diferencia entre ambas es la red y el tiempo de conexión.

Otros patrones que saltan a la vista:

| Lo que ves | Qué suele ser |
|---|---|
| Muchos spans iguales y seguidos | Problema N+1, o llamadas que podrían ir en paralelo |
| Un hueco sin spans | Trabajo sin instrumentar, o espera de un hilo |
| Un span repetido con error | Reintentos |

## Cómo viaja el contexto

¿Cómo sabe `adder` que su trabajo pertenece a la misma petición? Porque cada llamada HTTP lleva una cabecera estándar:

```text
traceparent: 00-c0b3aa82caf16f522386459f5290a494-b35c690050977bd0-01
```

Incluye el `traceId` y el span que llama. Quarkus la agrega al enviar con REST Client y la lee al recibir. Con Kafka viaja
en las cabeceras del mensaje. Si un servicio intermedio la elimina, la traza se corta ahí.

## OpenTelemetry

**OpenTelemetry** es el estándar para generar y transportar telemetría. No almacena ni dibuja: eso lo hacen Jaeger,
Grafana Tempo o AWS X-Ray. Tu código no depende de cuál uses.

Al agregar `quarkus-opentelemetry` quedan instrumentados los endpoints y los clientes REST, sin cambiar el código:

```properties
quarkus.otel.service.name=adder
quarkus.otel.exporter.otlp.traces.endpoint=http://localhost:4317
quarkus.otel.exporter.otlp.traces.protocol=grpc
quarkus.otel.metrics.enabled=false
quarkus.otel.logs.enabled=false
```

### Dos cambios de Quarkus 4 que conviene conocer

**El protocolo por defecto es HTTP, no gRPC.** Cada uno usa un puerto:

| Protocolo | Puerto | Valor |
|---|---:|---|
| HTTP | 4318 | `http/protobuf` (por defecto) |
| gRPC | 4317 | `grpc` |

Si apuntas al 4317 sin indicar `grpc`, la aplicación funciona, los tests pasan y **no llega ninguna traza**. Es un fallo
silencioso, y ocurrió al actualizar los laboratorios de este libro.

**También se exportan métricas y logs.** Jaeger solo admite trazas, así que rechaza lo demás y el log se llena de avisos.
Por eso el laboratorio los desactiva. Si tu destino es un OpenTelemetry Collector, déjalos activos.

## Spans propios

La instrumentación automática no ve lo que ocurre dentro de tu código. Para medir un método:

```java
@WithSpan("calcular-descuento")
public Discount calculate(@SpanAttribute("customerType") String type) { ... }
```

Añádelos donde haya trabajo relevante, no en cada método. Los atributos admiten valores únicos, como el id de un pedido,
porque aquí no existe el problema de cardinalidad de las métricas. Los datos personales, en cambio, siguen sin tener
cabida.

## Muestreo

Guardar todas las trazas de un servicio con mucho tráfico es caro, y la mayoría son iguales. El **muestreo** conserva una
parte:

```properties
quarkus.otel.traces.sampler=parentbased_traceidratio
quarkus.otel.traces.sampler.arg=0.1
```

Esto guarda el 10 %. La parte `parentbased` es importante: respeta la decisión del servicio que inició la traza. Sin ella,
cada servicio decidiría por su cuenta y tendrías trazas incompletas.

El sampler se fija **al compilar**; la proporción se puede cambiar al arrancar.

| Entorno | Proporción |
|---|---|
| Desarrollo y laboratorio | 100 % |
| Producción con poco tráfico | 100 % |
| Producción con mucho tráfico | 1 a 10 % |

El inconveniente es que el error raro puede quedar fuera de la muestra. El *tail sampling*, que hace el Collector, decide
**al final** y puede conservar todas las que fallaron o fueron lentas.

## Unir las trazas con los logs

```properties
quarkus.log.console.format=%d{HH:mm:ss} %-5p traceId=%X{traceId}, spanId=%X{spanId} [%c{2.}] %s%e%n
```

```text
16:27:49 INFO  traceId=c0b3aa82caf16f522386459f5290a494 [co.jo.tr.AdderResource] Adding 5*4 to 3
16:27:49 INFO  traceId=c0b3aa82caf16f522386459f5290a494 [co.jo.tr.MultiplierResource] Multiplying 5 to 4
```

Son dos servicios y un mismo identificador. Con él pasas de la traza al log exacto. Devuélvelo también en las respuestas de
error: cuando un usuario reporte un problema, tendrás por dónde empezar.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| No aparece ninguna traza | Puerto y protocolo no coinciden |
| `Failed to export logs` | El destino solo admite trazas |
| La traza se corta entre dos servicios | Falta la extensión en uno, o un proxy elimina `traceparent` |
| Trazas incompletas | Sampler sin `parentbased` |
| El span no aparece con `@WithSpan` | El objeto no es un bean |

## Resumen

- Una traza muestra el recorrido; un span, un paso.
- El contexto viaja en la cabecera `traceparent`.
- En Quarkus 4, comprueba el protocolo: HTTP en el 4318, gRPC en el 4317.
- Muestrea respetando la decisión del servicio inicial.
- El `traceId` en los logs une todo.

## Preguntas de repaso

1. Un span dura 500 ms y sus hijos suman 480 ms. ¿Dónde está el problema?
2. ¿Por qué un muestreo sin `parentbased` produce trazas incompletas?
3. Actualizas a Quarkus 4 y dejan de llegar trazas sin ningún error. ¿Qué revisas?
4. ¿Por qué el id de un pedido es válido en un span y no en una métrica?

## Laboratorio

Sigue la guía [LAB 23: Monitor Trace](../20-monitor-trace-start/LAB-23-GUIDE.md).

**Reto adicional:** resuelve `1+2+3+4` y dibuja en papel el árbol que esperas. Después compáralo con Jaeger.
