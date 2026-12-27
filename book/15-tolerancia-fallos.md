# Capítulo 15. Políticas de tolerancia a fallos

> **Laboratorio:** [`15-tolerance-policies-start`](../15-tolerance-policies-start) ·
> **Solución:** [`15-tolerance-policies-solution`](../15-tolerance-policies-solution)

**Al terminar este capítulo podrás:**

- explicar cómo se propaga un fallo entre servicios;
- aplicar timeouts, reintentos, circuit breakers, fallbacks y bulkheads;
- elegir la política según el tipo de fallo;
- combinarlas sin empeorar la situación.

## Todo falla, y lo lento es peor

Si una petición atraviesa 10 servicios y cada uno está disponible el 99,9 % del tiempo, el conjunto queda en torno al
99 %: más de siete horas de fallos al mes. No se trata de evitar los fallos, sino de **limitar su alcance**.

El caso más dañino no es el servicio caído, que responde con un error inmediato, sino el **lento**. Sus clientes esperan,
acumulan hilos ocupados y dejan de responder también. El problema sube por la cadena: es un **fallo en cascada**.

SmallRye Fault Tolerance ofrece cinco políticas como anotaciones:

| Política | Protege de |
|---|---|
| `@Timeout` | Esperar demasiado |
| `@Retry` | Fallos breves |
| `@CircuitBreaker` | Insistir ante un servicio que está mal |
| `@Fallback` | Quedarse sin respuesta |
| `@Bulkhead` | Que una dependencia consuma todos los recursos |

## `@Timeout`

```java
@Timeout(200)
public String getStatus() { ... }
```

Es la primera política que debes aplicar, y la que falta con más frecuencia. **Toda llamada remota necesita un límite.**

Para elegir el valor, mira la latencia habitual del servicio. Un punto de partida razonable es algo por encima del
percentil 99. Demasiado bajo provoca fallos falsos; demasiado alto no protege.

## `@Retry`

```java
@Retry(maxRetries = 5)
public Info getInfo() { ... }
```

En el laboratorio, `InfoService` falla cuatro de cada cinco veces. El cliente nunca lo nota:

```text
ERROR Request #1 has failed
ERROR Request #2 has failed
ERROR Request #3 has failed
ERROR Request #4 has failed
INFO  Request #5 has succeeded
```

Reintentar solo sirve si se cumplen **dos condiciones**:

1. El fallo es temporal. Un 400 o un 404 darán siempre lo mismo.
2. La operación es idempotente (capítulo 02). Repetir un pago puede cobrar dos veces.

Limítalo a las excepciones adecuadas y espera entre intentos:

```java
@Retry(maxRetries = 3, delay = 200, jitter = 100, retryOn = TimeoutException.class)
```

El `jitter` añade una variación aleatoria. Sin ella, mil clientes que fallaron a la vez reintentarían también a la vez.

### Los reintentos se multiplican

Si A reintenta 3 veces y llama a B, que reintenta 3 veces a C, una sola petición puede convertirse en **16 llamadas** a C
(4 × 4), justo cuando C tiene problemas. Reintenta en un único nivel de la cadena.

### Timeout y retry juntos

```java
@Timeout(200)
@Retry(maxRetries = 5, retryOn = TimeoutException.class)
public String getStatus() { ... }
```

El límite se aplica a **cada intento**. En el laboratorio, los cuatro primeros se interrumpen a los 200 ms y el quinto
responde: 0,9 segundos en total. En el peor caso serían 6 × 200 ms. Haz siempre esa cuenta: ¿puede tu usuario esperarlo?

## `@CircuitBreaker`

Un interruptor eléctrico corta la corriente antes de que se queme la instalación. Este corta las llamadas a un servicio
que está fallando:

```java
@CircuitBreaker(requestVolumeThreshold = 6, delay = 3000)
public Double predictSystemLoad() { ... }
```

| Estado | Qué hace | Pasa a |
|---|---|---|
| Cerrado | Deja pasar y observa las últimas 6 llamadas | Abierto, si falla la mitad |
| Abierto | Rechaza al instante, sin llamar | Semiabierto, tras 3 segundos |
| Semiabierto | Deja pasar una de prueba | Cerrado si funciona; abierto si falla |

Nueve llamadas seguidas en el laboratorio dieron:

```text
200 500 500 500 500 500 503 503 503
```

Las seis primeras llegan al servicio. Al superar el umbral, el circuito se abre y las siguientes reciben 503 en el acto.
Tres segundos después se permite una de prueba, que funciona.

Gana quien llama, porque no espera. Y gana el servicio con problemas, que deja de recibir carga y puede recuperarse.

Cuando el circuito está abierto se lanza `CircuitBreakerOpenException`. Tradúcela a un 503: es un fallo temporal, no un
error interno.

## `@Fallback`

Una respuesta alternativa cuando todo lo demás falla:

```java
@Fallback(fallbackMethod = "getCpuStatsWithMissingValues")
public CpuStats getCpuStats() { ... }

public CpuStats getCpuStatsWithMissingValues() {
    return new CpuStats(series, 0.0, 0.0);
}
```

El método alternativo debe tener los mismos parámetros y el mismo tipo de retorno.

Un buen fallback es **sencillo y honesto**:

| Bueno | Malo |
|---|---|
| El último valor conocido, indicando su antigüedad | Un dato inventado que parece real |
| Una lista sin recomendaciones | Llamar a otro servicio que también puede fallar |
| Un mensaje claro | Aprobar un pago porque no respondió el antifraude |

El propio ejemplo del laboratorio se puede discutir: devuelve `0.0` como media. Quien lo lea puede creer que la CPU está
en reposo. Un valor ausente sería más honesto.

## `@Bulkhead`

Los barcos se dividen en compartimentos para que una vía de agua no los hunda. Un *bulkhead* limita cuántas llamadas
simultáneas se hacen a una dependencia:

```java
@Bulkhead(10)
public Report generate() { ... }
```

Aunque los informes se vuelvan lentos, solo ocuparán 10 hilos. La llamada número 11 se rechaza de inmediato.

## Combinar

Cuando un método tiene varias anotaciones, se aplican siempre en este orden, de fuera hacia dentro:

```text
Fallback( Retry( CircuitBreaker( Timeout( Bulkhead( método ) ) ) ) )
```

De ahí se deduce que cada reintento cuenta para el circuit breaker, y que el fallback solo actúa cuando se agotaron los
reintentos.

Los valores se pueden cambiar sin recompilar, algo muy útil durante un incidente:

```properties
quarkus.fault-tolerance."com.joedayz.training.status.StatusService/getStatus".timeout.value=500
```

**Receta para una llamada remota de lectura:** timeout, un par de reintentos con espera, circuit breaker y un fallback si
existe uno honesto.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| Se duplican operaciones | Se reintenta algo que no es idempotente |
| El servicio se recupera y vuelve a caer | Reintentos sin `jitter` |
| El circuito nunca se abre | Pocas llamadas para alcanzar el umbral |
| Las anotaciones no hacen nada | El objeto se creó con `new` y no es un bean |
| Nadie nota que algo falla | El fallback oculta el problema; registra y mide su uso |

## Resumen

- La lentitud es más peligrosa que la caída.
- Toda llamada remota necesita un timeout.
- Reintenta solo fallos temporales de operaciones idempotentes.
- El circuit breaker protege a ambos lados.
- Un fallback no debe mentir.

## Preguntas de repaso

1. ¿Por qué un servicio lento puede hacer más daño que uno caído?
2. A reintenta 2 veces a B, y B reintenta 2 veces a C. ¿Cuántas llamadas recibe C como máximo?
3. ¿Qué política usarías si el servicio de recomendaciones falla durante una hora?
4. Un pago devuelve timeout. ¿Lo reintentas?

## Laboratorio

Sigue la guía [LAB 18: Tolerance Policies](../15-tolerance-policies-start/monitor/LAB18.md).

**Reto adicional:** cambia `getCpuStatsWithMissingValues` para que no informe de una media falsa.
