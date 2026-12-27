# LAB 23: VIRTUAL THREADS CON QUARKUS

**Autor:** José Díaz
**Github Repo:** https://github.com/joedayz/quarkus-joedayz-2027.git

## Objetivo

Medir qué ocurre cuando un servicio con llamadas bloqueantes recibe muchas peticiones a la vez, y mejorarlo con virtual threads sin saturar a los servicios de los que depende.

## Prerrequisitos

- Java 25
- Maven 3.9 o superior, o el wrapper incluido (`mvnw`)

## El escenario

`GET /courses/{id}` reúne el precio y la valoración de un curso. Cada dato viene de un servicio remoto simulado que tarda 500 ms. El pool de hilos de Quarkus está limitado a 10 para que el efecto se note con poca carga.

| Archivo | Qué contiene |
|---|---|
| `CourseResource` | El endpoint que vas a mejorar |
| `CatalogClient` | Las llamadas remotas simuladas |
| `LoadTest.java` | Un generador de carga |

## Paso 1: Medir el punto de partida

Inicia la aplicación:

```bash
mvn quarkus:dev
```

En otra terminal, en la carpeta del proyecto, envía 50 peticiones simultáneas. El comando es el mismo en Windows, Linux y macOS:

```bash
java LoadTest.java 50
```

Resultado aproximado:

```
Peticiones correctas: 50/50
Tiempo total: 5082 ms
Pico de llamadas al proveedor de precios: 10
```

**Analiza:** cada petición ocupa un hilo durante 1 segundo (500 ms + 500 ms) y solo hay 10 hilos. Las 50 peticiones se atienden en 5 tandas de 1 segundo.

> La primera medición en modo dev puede tardar más, porque incluye la carga de clases. Repítela.

## Paso 2: Ejecutar los tests

```bash
mvn test
```

De los 4 tests, fallan 2: `runsOnVirtualThread` y `handlesConcurrentRequests`.

## Paso 3: Usar un virtual thread por petición

En `CourseResource`, anota el método `get`:

```java
import io.smallrye.common.annotation.RunOnVirtualThread;
```

```java
@GET
@Path("/{id}")
@RunOnVirtualThread
public CourseSummary get(long id) {
```

Repite la medición:

```
Tiempo total: 1057 ms
Pico de llamadas al proveedor de precios: 50
```

**Analiza:** el código sigue siendo secuencial y bloqueante, pero esperar ya no ocupa un hilo de plataforma. Todas las peticiones avanzan a la vez.

> **Alternativa:** Quarkus 4 permite aplicar esto a todos los endpoints bloqueantes con una propiedad en `application.properties`:
>
> ```properties
> quarkus.rest.blocking.signatures.execution.mode=virtual-thread
> ```
>
> Es una propiedad de build. Un endpoint concreto puede excluirse con `@Blocking`.

## Paso 4: Pedir los dos datos en paralelo

El precio y la valoración no dependen entre sí. Inyecta el executor de virtual threads:

```java
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

import io.quarkus.virtual.threads.VirtualThreads;
```

```java
@Inject
@VirtualThreads
ExecutorService virtualThreads;
```

Y modifica el cuerpo del método:

```java
var price = CompletableFuture.supplyAsync(() -> catalog.price(id), virtualThreads);
var rating = CompletableFuture.supplyAsync(() -> catalog.rating(id), virtualThreads);
return new CourseSummary(id, price.join(), rating.join(), Thread.currentThread().isVirtual());
```

Repite la medición:

```
Tiempo total: 548 ms
Pico de llamadas al proveedor de precios: 50
```

**Analiza:** ahora cada petición dura lo que la llamada más lenta, no la suma de ambas.

## Paso 5: Proteger al proveedor de precios

Observa el pico: el proveedor recibe 50 llamadas a la vez, pero solo admite 20. Antes, el pool de 10 hilos lo protegía sin que nadie lo hubiera decidido. Al quitar ese límite, hay que ponerlo de forma explícita.

Ejecuta los tests: ahora falla `respectsPriceProviderLimit`.

En `CatalogClient`, agrega un semáforo:

```java
import java.util.concurrent.Semaphore;
```

```java
private final Semaphore priceProviderLimit = new Semaphore(20);
```

```java
public double price(long id) {
    priceProviderLimit.acquireUninterruptibly();
    try {
        return callPriceProvider(id);
    } finally {
        priceProviderLimit.release();
    }
}
```

Repite la medición:

```
Tiempo total: 1559 ms
Pico de llamadas al proveedor de precios: 20
```

**Analiza:** el tiempo sube, porque los precios se piden en 3 tandas de 500 ms. Es el precio de no derribar un servicio ajeno, y sigue siendo tres veces más rápido que al inicio.

## Paso 6: Verificar

```bash
mvn test
```

```
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
```

## Resumen de mediciones

Completa la tabla con tus resultados:

| Etapa | Tiempo de referencia | Pico de referencia | Tu tiempo | Tu pico |
|---|---:|---:|---|---|
| Hilos de plataforma | 5,1 s | 10 | | |
| Virtual threads | 1,1 s | 50 | | |
| Virtual threads en paralelo | 0,5 s | 50 | | |
| Con límite al proveedor | 1,6 s | 20 | | |

## Para pensar

1. ¿Qué pasaría si, en lugar de esperar, cada petición calculara durante 1 segundo números primos?
2. ¿Por qué no conviene crear un pool de virtual threads para limitar la concurrencia?
3. Si el servicio usara una base de datos con un pool de 16 conexiones, ¿dónde se formaría la cola?

---

**Enjoy!**

**Joe**
