# Capítulo 23. Virtual threads

> **Laboratorio:** [`23-async-virtual-threads-start`](../23-async-virtual-threads-start) ·
> **Solución:** [`23-async-virtual-threads-solution`](../23-async-virtual-threads-solution)

**Al terminar este capítulo podrás:**

- explicar qué es un virtual thread y qué problema resuelve;
- activarlos en Quarkus, por endpoint o para toda la aplicación;
- ejecutar llamadas en paralelo con código sencillo;
- proteger los recursos que no escalan;
- elegir entre código imperativo, reactivo y virtual threads.

## Lo mejor de dos mundos

En el capítulo 07 viste que un hilo que espera es un hilo perdido, y que el modelo reactivo lo resuelve a cambio de un
código más difícil. Los **virtual threads**, disponibles desde Java 21, ofrecen otra salida: escribir código secuencial
y dejar que la JVM se ocupe de la espera.

| | Hilo de plataforma | Virtual thread |
|---|---|---|
| Corresponde a | Un hilo del sistema operativo | Un objeto de la JVM |
| Memoria | Del orden de 1 MB reservado para su pila | Unos pocos KB, según lo que use |
| Cantidad razonable | Cientos o miles | Cientos de miles |
| Se reutilizan | Sí, en un pool | No: se crea uno por tarea |

Un virtual thread se ejecuta **montado** sobre un hilo de plataforma, llamado *carrier*. Cuando hace algo que bloquea,
como leer de la red, la JVM lo desmonta y ese carrier atiende a otro. Al llegar la respuesta, continúa donde estaba.

Tu código sigue diciendo `var price = catalog.price(id);`. La espera ya no cuesta un hilo del sistema.

## En Quarkus

Por método o por clase:

```java
@GET
@Path("/{id}")
@RunOnVirtualThread
public CourseSummary get(long id) { ... }
```

O, desde Quarkus 4, para todos los endpoints bloqueantes:

```properties
quarkus.rest.blocking.signatures.execution.mode=virtual-thread
```

Es una propiedad de build. Los métodos que devuelven `Uni` siguen en el event loop, y puedes excluir uno con
`@Blocking`.

## Medirlo

El laboratorio reúne dos datos remotos que tardan 500 ms cada uno. Con 50 peticiones simultáneas y un pool de 10 hilos:

| Etapa | Tiempo total | Llamadas simultáneas al proveedor |
|---|---:|---:|
| Hilos de plataforma | 5,1 s | 10 |
| Virtual threads | 1,1 s | 50 |
| Virtual threads, en paralelo | 0,5 s | 50 |
| Lo anterior, con límite | 1,6 s | 20 |

**Primera a segunda fila:** cambia una anotación. Las peticiones dejan de hacer fila por un hilo.

Observa lo que *no* cambió: cada petición individual sigue tardando 1 segundo. Los virtual threads mejoran la
**capacidad**, no la velocidad de cada operación.

### En paralelo

Los dos datos no dependen entre sí, así que pueden pedirse a la vez:

```java
@Inject
@VirtualThreads
ExecutorService virtualThreads;

var price = CompletableFuture.supplyAsync(() -> catalog.price(id), virtualThreads);
var rating = CompletableFuture.supplyAsync(() -> catalog.rating(id), virtualThreads);
return new CourseSummary(id, price.join(), rating.join(), true);
```

`join()` bloquea, y no importa: bloquea un virtual thread. Ahora cada petición sí dura la mitad.

> Java prepara una forma mejor de coordinar tareas, la *structured concurrency*. En Java 25 todavía es una función
> preliminar, y por eso no la usamos.

## El límite que nadie había puesto

Mira la última columna de la tabla. Con 10 hilos, el proveedor recibía como máximo 10 llamadas. **El pool lo protegía sin
que nadie lo hubiera decidido.** Al eliminarlo, recibe las 50. Con 5 000 usuarios, recibiría 5 000.

Tienes que poner tú el límite:

```java
private final Semaphore priceProviderLimit = new Semaphore(20);

public double price(long id) {
    priceProviderLimit.acquireUninterruptibly();
    try {
        return callPriceProvider(id);
    } finally {
        priceProviderLimit.release();
    }
}
```

El tiempo sube de 0,5 a 1,6 segundos. Es el costo de no derribar un servicio ajeno, y sigue siendo tres veces mejor que
al principio.

Usa un semáforo, **no un pool de virtual threads**. Un pool existe para reutilizar algo caro, y un virtual thread es
barato. Lo que quieres limitar es el acceso al recurso.

### La base de datos

Es el caso más común. Con 1 000 virtual threads y un pool de 20 conexiones, 980 hilos esperan una. No es malo en sí,
porque esperar es barato, pero la cola se traslada: verás errores por no obtener una conexión a tiempo. Activar virtual
threads **no hace más rápida a la base de datos**.

## Cuándo no ayudan

**Cálculos.** Si la tarea usa la CPU sin parar, no hay esperas que aprovechar. Un virtual thread que calcula durante un
segundo ocupa su carrier todo ese tiempo e impide avanzar a otros. Usa un pool de hilos de plataforma del tamaño de los
núcleos.

**Pinning.** A veces un virtual thread no puede desmontarse y retiene su carrier. En Java 21 ocurría dentro de bloques
`synchronized`. **Desde Java 24 ese caso está resuelto**, una buena razón para usar Java 25. Queda sobre todo el código
nativo. Para detectarlo en pruebas, Quarkus ofrece la extensión `junit-virtual-threads` con `@ShouldNotPin`.

**`ThreadLocal` como caché.** Algunas bibliotecas guardan objetos costosos por hilo, pensando en que habrá pocos. Con un
hilo nuevo por petición, el objeto se crea siempre y se desperdicia memoria.

## Cómo elegir

| Situación | Modelo |
|---|---|
| Servicio nuevo con llamadas remotas o JDBC | **Virtual threads** |
| CRUD sencillo con poca concurrencia | Imperativo. Los virtual threads tampoco estorban |
| Flujos de datos, *streaming*, contrapresión | Reactivo |
| Cálculos intensivos | Pool de hilos de plataforma |
| Ya tienes código reactivo que funciona | Déjalo |

Los tres modelos conviven en una misma aplicación de Quarkus. Puedes decidir endpoint por endpoint.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| No mejora nada | El límite está en otra parte: base de datos, CPU o un servicio externo |
| El servicio externo empieza a fallar | Falta limitar la concurrencia |
| Errores al obtener una conexión | Más hilos que conexiones |
| Crece el uso de memoria | `ThreadLocal` como caché, o demasiadas peticiones en curso |
| `runsOnVirtualThread` falla | Falta la anotación, o el método devuelve `Uni` |

## Resumen

- Un virtual thread hace que esperar sea barato.
- Mejora la capacidad, no la velocidad de cada llamada.
- Al quitar el límite del pool, pon límites explícitos.
- No sirven para cálculos.
- Java 25 elimina el problema más común de *pinning*.

## Preguntas de repaso

1. Tras activar virtual threads, cada petición tarda lo mismo. ¿Es un error?
2. ¿Por qué limitar con un semáforo y no con un pool de virtual threads?
3. Tu servicio cifra archivos grandes. ¿Usarías virtual threads?
4. ¿Qué protegía el pool de 10 hilos sin que nadie lo supiera?

## Laboratorio

Sigue la guía
[LAB 23: Virtual Threads](<../23-async-virtual-threads-start/LAB 23 - QUARKUS VIRTUAL THREADS.md>).

**Reto adicional:** repite las mediciones con 500 peticiones y explica qué fila de la tabla cambia más.
