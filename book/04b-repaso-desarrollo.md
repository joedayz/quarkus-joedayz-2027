# Capítulo 04B. Repaso de desarrollo

> **Laboratorio:** [`04-develop-review-start`](../04-develop-review-start) ·
> **Solución:** [`04-develop-review-solution`](../04-develop-review-solution)

Este capítulo no introduce conceptos nuevos. Reúne configuración, REST, OpenAPI y persistencia en un solo servicio:
la gestión de ponentes de una conferencia.

## Qué vas a construir

| Operación | Requisitos |
|---|---|
| `GET /speakers` | Paginado y ordenado por `id` o `name` |
| `POST /speakers` | Responde 201 con las cabeceras `Location` e `id` |
| `DELETE /speakers/{id}` | 204, o 404 si no existe |

Cada ponente tiene varias charlas (`Talk`), que se guardan junto con él.

Antes de abrir la solución, intenta responder:

- ¿Qué valor de `cascade` necesita la relación con las charlas? ¿Por qué?
- ¿Qué métodos necesitan `@Transactional`?
- ¿Qué debe pasar si alguien pide `?sortBy=password`?

## Decisiones que vale la pena observar

### El orden recibido se compara con una lista

```java
private String filterSortBy(String sortBy) {
    if (!sortBy.equals("id") && !sortBy.equals("name")) {
        return "id";
    }
    return sortBy;
}
```

El nombre de una columna no puede enviarse como parámetro de la consulta. Por eso se acepta solo lo que está en la
lista. Un campo desconocido usa el orden por defecto; responder 400 también sería válido.

### La dirección del nuevo recurso se calcula

```java
uriInfo.getAbsolutePathBuilder().path("/{id}").build(speaker.id);
```

Así la cabecera `Location` es correcta en tu equipo y en producción, sin escribir el dominio en el código.

### La configuración de desarrollo lleva el prefijo `%dev`

```properties
%dev.quarkus.datasource.jdbc.url = jdbc:postgresql://localhost:5432/testing
%dev.quarkus.hibernate-orm.schema-management.strategy = drop-and-create
```

El artefacto empaquetado no contiene la dirección de ninguna base ni puede borrar tablas por accidente. En producción,
esos valores llegan como variables de entorno.

## Dos contenedores que se comunican

Es el punto donde más se tropieza. Dentro de un contenedor, `localhost` es **ese mismo contenedor**. Para que la
aplicación encuentre a la base de datos, ambos deben estar en la misma red y usar el nombre del contenedor:

```bash
podman network create devnet
podman network connect devnet dev-postgres

podman run --rm -p 8080:8080 --network devnet \
  -e QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://dev-postgres:5432/testing \
  -e QUARKUS_DATASOURCE_USERNAME=developer \
  -e QUARKUS_DATASOURCE_PASSWORD=developer \
  develop-review
```

| Desde | Dirección de la base de datos |
|---|---|
| Tu equipo | `localhost:5432` |
| Otro contenedor en la misma red | `dev-postgres:5432` |
| Un pod de Kubernetes | El nombre del `Service` (capítulo 14) |

El principio es siempre el mismo: la aplicación usa un **nombre**, y el entorno decide a dónde apunta.

## Lista de verificación de la Parte I

Puedes avanzar si respondes que sí a todo:

- [ ] Puedo predecir qué valor gana cuando una propiedad está en varios lugares.
- [ ] Sé qué código de estado devolver ante un dato inválido, un recurso inexistente y un fallo interno.
- [ ] Puedo explicar qué verbos HTTP son idempotentes.
- [ ] Reconozco un problema N+1 al leer el log de SQL.
- [ ] Mis listados tienen un límite.
- [ ] `drop-and-create` no aparece fuera de los perfiles `dev` y `test`.
- [ ] Sé por qué `localhost` falla dentro de un contenedor.
- [ ] Puedo justificar con datos la elección entre JVM y nativo.

## Laboratorio

Sigue la guía
[LAB 5.5: Develop Review](<../04-develop-review-start/develop-review/LAB 5.5 - QUARKUS DEVELOP REVIEW.md>).
