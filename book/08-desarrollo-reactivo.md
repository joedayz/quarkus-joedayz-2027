# Capítulo 08. Desarrollo reactivo con base de datos

> **Laboratorio:** [`08-reactive-develop-start`](../08-reactive-develop-start) ·
> **Solución:** [`08-reactive-develop-solution`](../08-reactive-develop-solution)

**Al terminar este capítulo podrás:**

- construir un CRUD reactivo completo;
- entender qué son la sesión y la transacción en Hibernate Reactive;
- encadenar operaciones que dependen unas de otras;
- manejar errores y probar código reactivo.

## Reactivo hasta el fondo

Una cadena reactiva es tan buena como su eslabón más lento. Si el endpoint devuelve `Uni` pero la consulta usa JDBC,
el hilo se bloquea igual. Por eso cambia también el driver:

| | Tradicional | Reactivo |
|---|---|---|
| Driver | `quarkus-jdbc-postgresql` | `quarkus-reactive-pg-client` |
| ORM | `quarkus-hibernate-orm-panache` | `quarkus-hibernate-reactive-panache` |
| URL | `quarkus.datasource.jdbc.url` | `quarkus.datasource.reactive.url` |
| Devuelve | `T`, `List<T>` | `Uni<T>`, `Uni<List<T>>` |

Las entidades y las anotaciones son las mismas del capítulo 03. Cambia el paquete de `PanacheEntity`, que ahora es
`io.quarkus.hibernate.reactive.panache`, y fijarse en ese `import` ahorra más de un disgusto.

## Un CRUD reactivo

```java
@Path("/suggestion")
public class SuggestionResource {

    @POST
    @WithTransaction
    public Uni<Suggestion> create(Suggestion newSuggestion) {
        return newSuggestion.persist();
    }

    @GET
    @Path("/{id}")
    public Uni<Suggestion> get(Long id) {
        return Suggestion.findById(id);
    }

    @DELETE
    @WithTransaction
    public Uni<Long> deleteAll() {
        return Suggestion.deleteAll();
    }
}
```

`GET` con un identificador inexistente devuelve 204, porque el `Uni` termina con `null`. Para responder 404 hay que
decirlo:

```java
return Suggestion.<Suggestion>findById(id)
        .onItem().ifNull().failWith(NotFoundException::new);
```

## Sesión y transacción

Toda operación de Hibernate necesita una **sesión**: es el contexto de persistencia del capítulo 03. En código
tradicional está asociada al hilo. En el reactivo no puede ser así, porque una petición puede pasar por varios
momentos y un hilo atiende muchas. La sesión viaja con el contexto de la petición.

| Quiero | Uso |
|---|---|
| Leer desde un endpoint que devuelve `Uni` | Nada: Quarkus abre la sesión |
| Escribir | `@WithTransaction` |
| Leer desde otro tipo de bean | `@WithSession` |
| Devolver un `Multi` | `Panache.withSession(...)` |

El último caso merece atención. Este código compila, y falla al ejecutarse con `No current Mutiny.Session found`:

```java
@GET
public Multi<Suggestion> list() {
    return Suggestion.<Suggestion>listAll()
            .onItem().transformToMulti(list -> Multi.createFrom().iterable(list));
}
```

La sesión automática y las anotaciones funcionan con `Uni`, no con `Multi`. La solución es abrirla de forma explícita:

```java
return Panache.withSession(() -> Suggestion.<Suggestion>listAll())
        .onItem().transformToMulti(list -> Multi.createFrom().iterable(list));
```

> Observa además que aquí `Multi` no aporta mucho: la lista completa ya está en memoria. `Uni<List<Suggestion>>` sería
> más simple. `Multi` brilla cuando los elementos llegan poco a poco.

## Encadenar operaciones

Cuando un paso necesita el resultado del anterior, se encadenan con `flatMap`. Supongamos que hay que comprobar que el
cliente existe antes de guardar:

```java
@WithTransaction
public Uni<Suggestion> create(Suggestion suggestion) {
    return Client.findById(suggestion.clientId)
            .onItem().ifNull().failWith(() -> new BadRequestException("El cliente no existe"))
            .flatMap(client -> suggestion.persist());
}
```

La diferencia entre `map` y `flatMap` es simple:

- **`map`**: la función devuelve un valor. *Convertir*.
- **`flatMap`**: la función devuelve otro `Uni`. *Hacer algo más, también asíncrono*.

Si usas `map` con una función que devuelve `Uni`, obtienes un `Uni<Uni<T>>`, y la segunda operación no se ejecuta.

### En paralelo, con cuidado

`Uni.combine()` permite lanzar llamadas a **servicios** distintos a la vez. No lo uses con dos consultas de la misma
sesión: una sesión de Hibernate Reactive no admite operaciones simultáneas. Encadénalas.

## Errores

En código secuencial usas `try/catch`. En una cadena, el fallo viaja por ella hasta que alguien lo atiende:

```java
return Suggestion.<Suggestion>findById(id)
        .onItem().ifNull().failWith(NotFoundException::new)
        .onFailure(TimeoutException.class).retry().atMost(2);
```

- `recoverWithItem` reemplaza el fallo por un valor.
- `transform` lo convierte en otra excepción.
- `retry` repite la operación. Úsalo solo si es segura de repetir.
- Lo que nadie atiende llega a Quarkus, que responde con un error HTTP.

## Pruebas

Con REST Assured, la prueba de un endpoint reactivo es idéntica a la de uno tradicional. La reactividad es un detalle
interno:

```java
@Test
public void testListEndpoint() {
    createSuggestion(3L, 105L);
    createSuggestion(3L, 106L);

    Suggestion[] suggestions = given()
            .when().get()
            .then().statusCode(200)
            .extract().as(Suggestion[].class);

    assertThat(suggestions).hasSize(2);
}
```

Este test existe por una buena razón: el error de `Multi` descrito antes estuvo en la solución del laboratorio y nadie
lo notó, porque **ningún test llamaba a ese endpoint**. Que todos los tests pasen solo dice algo sobre lo que prueban.

Para probar un método que devuelve `Uni` sin pasar por HTTP, se usa `@RunOnVertxContext` con `UniAsserter`.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| `No current Mutiny.Session found` | Falta `@WithSession`, `@WithTransaction` o `Panache.withSession` |
| No se guarda y no hay error | Un `Uni` que nadie devuelve, o `map` en lugar de `flatMap` |
| `Session/EntityManager is closed` | Se usa una entidad fuera de su sesión |
| Un 204 donde esperabas 404 | El `Uni` terminó en `null` |
| Error al usar `Uni.combine()` con consultas | Dos operaciones a la vez en la misma sesión |

## Resumen

- Reactivo significa toda la cadena, incluido el driver.
- Las escrituras necesitan `@WithTransaction`; un `Multi` necesita la sesión explícita.
- `map` convierte; `flatMap` encadena.
- Desde fuera, un endpoint reactivo se prueba como cualquier otro.

## Preguntas de repaso

1. ¿Qué ganas si el endpoint devuelve `Uni`, pero el repositorio usa JDBC?
2. ¿Por qué la sesión no puede estar asociada al hilo?
3. Escribiste `.map(x -> repository.save(x))` y no se guarda nada. ¿Por qué?
4. ¿Cuándo elegirías `Multi<T>` en lugar de `Uni<List<T>>`?

## Laboratorio

Sigue la guía [LAB 11: Reactive Develop](../08-reactive-develop-start/LAB-11-GUIA.md).

**Reto adicional:** responde 404 cuando la sugerencia no exista y escribe primero el test que lo comprueba.
