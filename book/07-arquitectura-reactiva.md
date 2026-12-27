# Capítulo 07. Arquitectura reactiva

> **Laboratorio:** [`07-reactive-architecture-start`](../07-reactive-architecture-start) ·
> **Solución:** [`07-reactive-architecture-solution`](../07-reactive-architecture-solution)

**Al terminar este capítulo podrás:**

- explicar por qué un hilo bloqueado limita a un servicio;
- distinguir el event loop de un pool de hilos;
- leer y escribir código sencillo con `Uni` y `Multi`;
- reconocer y evitar el bloqueo del event loop.

## Un hilo esperando es un hilo perdido

El servicio `products` consulta los precios en otro servicio que tarda 2 segundos. En el modelo tradicional, cada
petición ocupa un hilo desde que llega hasta que se responde. Durante esos 2 segundos el hilo no hace nada: espera.

El laboratorio limita la aplicación a un hilo para que el efecto se vea con claridad. Estas son las mediciones con 10
peticiones simultáneas:

| Versión | Tiempo total |
|---|---:|
| Bloqueante | 20,6 s |
| Reactiva | 2,4 s |

En la primera, las peticiones hacen fila: 10 × 2 segundos. En la segunda, el mismo hilo inicia las diez llamadas y
atiende cada respuesta cuando llega.

En producción no tendrás un hilo sino, por ejemplo, 200. El problema es el mismo, solo que aparece con más carga: 200
peticiones lentas dejan sin respuesta a la número 201, aunque la CPU esté libre.

## Dos formas de atender peticiones

| | Pool de hilos | Event loop |
|---|---|---|
| Hilos | Muchos, uno por petición | Pocos, según los núcleos |
| Mientras espera la red | El hilo queda ocupado | El hilo atiende otra petición |
| Código | Secuencial y familiar | Por etapas: *cuando llegue, haz esto* |
| Riesgo principal | Agotar el pool | Bloquear el event loop |

Un **event loop** es un hilo que repite un ciclo: toma un evento, lo atiende rápido y pasa al siguiente. Funciona
mientras nadie lo detenga.

En Quarkus, esta capa la aporta **Vert.x**, sobre Netty. Todas las peticiones HTTP llegan primero a un event loop,
incluso en aplicaciones con código tradicional: en ese caso, Quarkus pasa el trabajo a un hilo del pool.

### Qué significa «reactivo»

El Manifiesto Reactivo describe sistemas con cuatro cualidades:

- **Responsivos:** contestan a tiempo.
- **Resilientes:** siguen respondiendo cuando algo falla.
- **Elásticos:** se adaptan a la carga.
- **Orientados a mensajes:** se comunican de forma asíncrona, sin esperarse unos a otros.

Conviene separar dos ideas. La **programación reactiva**, de este capítulo, es una técnica dentro de un servicio. Un
**sistema reactivo** es un diseño entre servicios, y su pieza central son los eventos del capítulo 09. Puedes tener
cualquiera de los dos sin el otro.

## Mutiny: `Uni` y `Multi`

Mutiny es la biblioteca reactiva de Quarkus. Usa dos tipos:

| Tipo | Representa | Ejemplo |
|---|---|---|
| `Uni<T>` | Un resultado futuro, o un fallo | Una consulta por id |
| `Multi<T>` | Una secuencia de cero o más elementos | Mensajes de Kafka |

El cambio del laboratorio es pequeño. El cliente devuelve un `Uni`:

```java
@GET
@Path("/history/{productId}")
Uni<ProductPriceHistory> getProductPriceHistory(@PathParam("productId") Long productId);
```

Y el recurso lo entrega sin esperarlo:

```java
@GET
@Path("/{productId}/priceHistory")
public Uni<ProductPriceHistory> getProductPriceHistory(@PathParam("productId") Long productId) {
    return pricesService.getProductPriceHistory(productId);
}
```

### Un `Uni` es una receta

Un `Uni` no hace nada hasta que alguien se **suscribe**. Quarkus lo hace por ti cuando lo devuelves desde un endpoint.
Si lo creas y lo ignoras, la operación nunca se ejecuta:

```java
repository.save(order);          // No guarda nada: nadie se suscribe
return repository.save(order);   // Correcto
```

Es el error más común al empezar.

### Encadenar pasos

```java
return pricesService.getProductPriceHistory(id)
        .onItem().transform(history -> summarize(history))
        .onFailure().recoverWithItem(PriceSummary.empty());
```

Se lee casi como una frase: *cuando llegue el elemento, transfórmalo; si falla, usa este valor*.

| Necesitas | Operación |
|---|---|
| Convertir el resultado | `onItem().transform(...)` o `map(...)` |
| Encadenar otra operación asíncrona | `onItem().transformToUni(...)` o `flatMap(...)` |
| Responder ante un fallo | `onFailure().recoverWithItem(...)` |
| Limitar la espera | `ifNoItem().after(...).fail()` |
| Combinar dos resultados en paralelo | `Uni.combine().all().unis(a, b)` |

## No bloquees el event loop

Hay pocos event loops. Si uno se detiene, **todas** las peticiones que atiende se detienen con él. El laboratorio
incluye un endpoint que duerme 30 segundos para mostrarlo.

Quarkus decide dónde ejecutar un método según lo que devuelve:

| El método devuelve | Se ejecuta en |
|---|---|
| Un objeto normal | Un hilo del pool |
| `Uni` o `Multi` | El event loop |

Por eso el peligro está en un método que devuelve `Uni` y, por dentro, hace algo bloqueante: usar JDBC, leer un
archivo grande o llamar a `Thread.sleep`. Para esos casos existe `@Blocking`, que envía el método a un hilo del pool:

```java
@GET
@Blocking
@Path("/blocking")
public Uni<String> blocking() { ... }
```

Si se te escapa alguno, Vert.x avisa en el log con `Thread blocked`. Trata ese aviso como un error, no como ruido.

Otras operaciones que también bloquean: `synchronized` con mucha espera, cálculos largos y `uni.await()`, que convierte
código reactivo en bloqueante.

## ¿Conviene siempre?

No. El código reactivo cuesta más de leer, de depurar y de aprender.

| Situación | Modelo |
|---|---|
| CRUD con carga moderada | Imperativo |
| Muchas llamadas remotas y mucha concurrencia | Virtual threads o reactivo |
| Flujos continuos de datos, *streaming* | Reactivo |
| El equipo no conoce Mutiny y no hay un problema medido | Imperativo |

Desde Java 21 hay una tercera opción, los virtual threads, que logran un efecto parecido con código secuencial. Los
compararemos en el capítulo 23.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| La operación nunca se ejecuta | El `Uni` no se devuelve ni se encadena |
| `Thread blocked` en el log | Código bloqueante en el event loop |
| `The current thread cannot be blocked` | Se llamó a `await()` desde el event loop |
| Pasar a `Uni` no mejoró nada | Por dentro se sigue usando un cliente bloqueante |

## Resumen

- El límite de un servicio bloqueante suele ser el número de hilos, no la CPU.
- Un event loop atiende muchas peticiones con pocos hilos mientras nadie lo bloquee.
- Un `Uni` es una receta: sin suscripción no ocurre nada.
- Si un método reactivo debe bloquear, márcalo con `@Blocking`.

## Preguntas de repaso

1. Un servicio tiene 200 hilos y cada petición espera 1 segundo a otro servicio. ¿Cuántas peticiones por segundo
   atiende como máximo?
2. ¿Por qué `repository.save(order);`, sin usar el resultado, no guarda nada?
3. ¿Qué pasa si un endpoint que devuelve `Uni` ejecuta una consulta JDBC?
4. ¿Qué diferencia hay entre programación reactiva y sistema reactivo?

## Laboratorio

Sigue la guía
[LAB: Reactive Architecture](../07-reactive-architecture-start/LAB-REACTIVE-ARQUITECTURE.md).

**Reto adicional:** agrega un límite de 1 segundo a la llamada de precios y devuelve una lista vacía cuando se supere.
