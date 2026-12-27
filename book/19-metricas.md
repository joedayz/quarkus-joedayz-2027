# Capítulo 19. Métricas

> **Laboratorio:** [`19-monitor-metrics-start`](../19-monitor-metrics-start) ·
> **Solución:** [`19-monitor-metrics-solution`](../19-monitor-metrics-solution)

**Al terminar este capítulo podrás:**

- elegir entre contador, gauge y timer;
- crear métricas técnicas y de negocio con Micrometer;
- consultarlas en Prometheus y verlas en Grafana;
- decidir qué merece una alerta.

## Números que resumen

Un log describe un hecho. Una métrica resume millones en un número. Ocupa lo mismo con diez peticiones que con diez
millones, y por eso sirve para vigilar de forma continua.

**Micrometer** es la biblioteca que usa Quarkus. Tu código define las métricas, y un registro las envía al sistema
elegido. El laboratorio usa Prometheus, que las lee cada pocos segundos en `/q/metrics`.

## Tres tipos

| Tipo | Qué mide | Ejemplo |
|---|---|---|
| **Counter** | Algo que solo aumenta | Gastos creados |
| **Gauge** | Un valor que sube y baja | Elementos en una cola |
| **Timer** | Duración y cantidad | Tiempo para crear un gasto |

```java
@POST
public Expense create(Expense expense) {
    registry.counter("callsToPostExpenses").increment();
    return registry.timer("expenseCreationTime")
            .wrap((Supplier<Expense>) () -> expenseService.create(expense))
            .get();
}

@GET
@Counted("callsToGetExpenses")
public Set<Expense> list() { ... }
```

Tras tres consultas y una creación, `/q/metrics` muestra:

```text
callsToGetExpenses_total{method="list",result="success"} 3.0
callsToPostExpenses_total 1.0
expenseCreationTime_seconds_count 1
expenseCreationTime_seconds_sum 3.00279125
```

Un timer guarda dos cosas: **cuántas veces** (`count`) y el **tiempo total** (`sum`). De ahí sale la media. En este caso
revela algo de inmediato: crear un gasto tarda 3 segundos.

Un consejo sobre los gauges: Micrometer guarda una referencia débil al objeto que observan. Si nadie más lo usa, el
recolector de basura lo elimina y la métrica pasa a `NaN`.

### Lo que obtienes sin escribir código

Quarkus mide las peticiones HTTP, la JVM, el pool de conexiones y más:

```text
http_server_requests_seconds_count{method="GET",status="200",uri="/expenses"} 3
```

Antes de crear una métrica, comprueba que no exista.

## Etiquetas y cardinalidad

Las **etiquetas** permiten desglosar: por método, por estado, por ruta. Cada combinación distinta crea una serie en
Prometheus. De ahí la regla más importante de este capítulo:

> **Nunca uses como etiqueta un valor sin límite**: ni el id del usuario, ni el UUID del pedido, ni la URL completa.

Con un millón de usuarios tendrías un millón de series, y Prometheus dejaría de funcionar. Ese detalle pertenece a los
logs y a las trazas.

Observa que Quarkus etiqueta con `/expenses/{uuid}`, la plantilla, y no con la dirección real. Lo hace por este motivo.

## Métricas de negocio

La CPU puede estar perfecta mientras nadie logra comprar. Las métricas más valiosas suelen ser las que entiende alguien
de negocio: pedidos por minuto, pagos rechazados, estudiantes inscritos. Una caída brusca ahí detecta problemas que
ninguna métrica técnica muestra.

## Consultar con Prometheus

El valor de un contador («1 834 211 peticiones») no dice nada por sí solo. Interesa su **velocidad**:

```text
rate(http_server_requests_seconds_count[5m])
```

Las consultas que más usarás:

| Pregunta | Consulta |
|---|---|
| Peticiones por segundo | `sum(rate(http_server_requests_seconds_count[5m]))` |
| Proporción de errores | errores con `status=~"5.."` divididos entre el total |
| Tiempo medio | `rate(..._sum[5m]) / rate(..._count[5m])` |

### La media engaña

Si 99 peticiones tardan 10 ms y una tarda 10 segundos, la media es de 110 ms: no describe a nadie. Los **percentiles**
sí. *p95 = 300 ms* significa que el 95 % de las peticiones tardó 300 ms o menos.

Para calcularlos en Prometheus hacen falta histogramas:

```java
Timer.builder("expenseCreationTime")
        .publishPercentileHistogram()
        .register(registry);
```

```text
histogram_quantile(0.95, sum by (le) (rate(expenseCreationTime_seconds_bucket[5m])))
```

## Qué vigilar

Dos listas breves cubren casi todo:

| Método | Para | Qué mide |
|---|---|---|
| **RED** | Servicios | Peticiones por segundo (*Rate*), errores y duración |
| **USE** | Recursos | Uso, saturación y errores |

Un panel de Grafana con las tres gráficas de RED por servicio vale más que uno con cincuenta.

### Alertas útiles

Una alerta debe significar que **alguien tiene que actuar ahora**.

| Mala alerta | Mejor alerta |
|---|---|
| La CPU supera el 80 % | El p95 supera 1 segundo durante 10 minutos |
| Hubo un error | Más del 2 % de errores durante 5 minutos |
| Un pod se reinició | Hay menos réplicas de las necesarias |

Las primeras describen causas posibles; las segundas, **síntomas que sufre el usuario**. Una alerta que se ignora por
costumbre es peor que no tenerla.

## En AWS

- Amazon Managed Service for Prometheus y Managed Grafana mantienen las mismas consultas.
- CloudWatch se integra con Micrometer mediante una extensión de Quarkiverse.

En ambos casos el código no cambia. Es la ventaja de separar la definición de la métrica de su destino.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| Prometheus consume demasiada memoria | Etiquetas con valores ilimitados |
| La gráfica solo sube | Falta `rate()` |
| El gauge muestra `NaN` | El objeto observado fue eliminado |
| `@Counted` no cuenta | El método se llama desde un objeto que no es un bean |
| No existe `_bucket` | No se activó el histograma |

## Resumen

- Contador para sucesos, gauge para estados, timer para duraciones.
- Las etiquetas deben tener pocos valores posibles.
- Observa velocidades y percentiles, no totales ni medias.
- Mide también el negocio.
- Alerta por síntomas del usuario.

## Preguntas de repaso

1. ¿Qué tipo usarías para las conexiones activas? ¿Y para los pagos rechazados?
2. ¿Qué problema causaría la etiqueta `userId`?
3. La media es de 50 ms y hay quejas de lentitud. ¿Qué consultas?
4. ¿Por qué «CPU al 85 %» suele ser una mala alerta?

## Laboratorio

Sigue la guía [LAB 22: Monitor Metrics](../19-monitor-metrics-start/expense-service/LAB-22-GUIA.md).

**Reto adicional:** publica el histograma de `expenseCreationTime` y dibuja su p95 en Grafana.
