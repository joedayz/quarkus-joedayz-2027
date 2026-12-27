# Capítulo 02. Servicios REST

> **Laboratorio:** [`02-develop-rest-start`](../02-develop-rest-start) ·
> **Solución:** [`02-develop-rest-solution`](../02-develop-rest-solution)

**Al terminar este capítulo podrás:**

- diseñar una API alrededor de recursos;
- implementar endpoints y elegir el código de estado correcto;
- controlar la conversión entre Java y JSON;
- documentar la API con OpenAPI;
- consumir otro servicio con REST Client.

## Pensar en recursos

REST organiza una API alrededor de **recursos**: cosas con identidad propia, como un gasto. La URL dice *qué* y el
verbo HTTP dice *qué se hace*.

| Operación | Petición | Éxito | No existe |
|---|---|---|---|
| Listar | `GET /expenses` | 200 | |
| Consultar uno | `GET /expenses/{uuid}` | 200 | 404 |
| Crear | `POST /expenses` | 201 | |
| Reemplazar | `PUT /expenses/{uuid}` | 200 o 204 | 404 |
| Eliminar | `DELETE /expenses/{uuid}` | 204 | 404 |

Dos propiedades de los verbos importan mucho en sistemas distribuidos:

- **Seguro:** no modifica nada. `GET` lo es.
- **Idempotente:** repetirlo deja el sistema igual que hacerlo una vez. `GET`, `PUT` y `DELETE` lo son; `POST`, no.

¿Por qué importa? Si una petición se queda sin respuesta, el cliente no sabe si se procesó. Un `PUT` puede
repetirse sin peligro. Repetir un `POST` puede crear dos gastos. Volveremos a esto al hablar de reintentos, en el
capítulo 15.

## Endpoints con Quarkus REST

```java
@Path("/expenses")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ExpenseResource {

    @Inject
    ExpenseService expenseService;

    @GET
    public Set<Expense> list() {
        return expenseService.list();
    }

    @DELETE
    @Path("/{uuid}")
    public Set<Expense> delete(UUID uuid) {
        if (!expenseService.delete(uuid)) {
            throw new WebApplicationException(Response.Status.NOT_FOUND);
        }
        return expenseService.list();
    }
}
```

- `@Path` define la ruta. La del método se suma a la de la clase.
- `@Consumes` y `@Produces` declaran el formato de entrada y de salida.
- `{uuid}` es una variable de la ruta. Quarkus la asocia al parámetro del mismo nombre y la convierte a `UUID`.
- Para parámetros de consulta se usa `@QueryParam`, a menudo con `@DefaultValue`.

Observa que el recurso apenas tiene lógica: traduce entre HTTP y el servicio. Esa separación permite probar las
reglas de negocio sin levantar un servidor.

## Códigos de estado

El código de estado es parte del contrato: el cliente decide qué hacer según su valor. Estas son respuestas reales
del laboratorio:

| Petición | Código | Quién lo decide |
|---|---:|---|
| `GET` correcto | 200 | Quarkus: el método devuelve un valor |
| `PUT` correcto | 204 | Quarkus: el método es `void` |
| `DELETE` de un gasto inexistente | 404 | El código, con `WebApplicationException` |
| JSON mal formado | 400 | Quarkus, antes de llamar a tu método |
| `paymentMethod` con un valor desconocido | 400 | Quarkus, al convertir el enum |
| Cuerpo enviado como `text/plain` | 415 | Quarkus, según `@Consumes` |

La regla general: **4xx** significa que el cliente debe corregir algo; **5xx**, que falló el servidor y quizá
convenga reintentar. Devolver un 500 ante un dato inválido confunde a quien consume la API y a tus alertas.

En el laboratorio, el `POST` devuelve 200 porque el método retorna el objeto creado. Es válido, pero lo más preciso
es responder 201 e indicar dónde quedó el recurso:

```java
@POST
public Response create(Expense expense, @Context UriInfo uriInfo) {
    Expense created = expenseService.create(expense);
    URI location = uriInfo.getAbsolutePathBuilder().path(created.getUuid().toString()).build();
    return Response.created(location).entity(created).build();
}
```

## De Java a JSON

Con la extensión `quarkus-rest-jackson`, la conversión es automática:

```json
{
  "amount": 15.00,
  "creationDate": "2026-12-27T15:34:39.617233",
  "name": "OpenShift for Developers",
  "paymentMethod": "CREDIT_CARD",
  "uuid": "add7629f-ee1b-4db4-b3ad-e3cd363ad5c6"
}
```

Quarkus 4 usa **Jackson 3**. Si vienes de una versión anterior, conviene saber que:

| Cambio | Efecto |
|---|---|
| Paquetes `tools.jackson.*` | Cambian los `import` de `ObjectMapper` y similares |
| Las anotaciones siguen en `com.fasterxml.jackson.annotation` | `@JsonProperty` y `@JsonIgnore` no cambian |
| Propiedades en orden alfabético | El JSON se ve distinto, aunque significa lo mismo |
| Texto sobrante después del JSON | Ahora se rechaza con 400 |

Los campos desconocidos se ignoran, lo que permite que un servicio agregue datos sin romper a sus clientes.

### No expongas más de lo necesario

Devolver directamente la clase interna es cómodo, pero ata la API a tu modelo: renombrar un campo rompe a los
clientes, y un dato sensible puede salir sin que nadie lo note. Cuando la API sea pública, define un tipo de salida
propio. Un `record` basta:

```java
public record ExpenseResponse(UUID uuid, String name, BigDecimal amount) { }
```

## Documentar con OpenAPI

La extensión `quarkus-smallrye-openapi` genera la descripción de la API a partir del código:

- `/q/openapi`: el documento OpenAPI;
- `/q/swagger-ui`: una página para explorarla y probarla.

Swagger UI solo se incluye en modo dev y test. El laboratorio lo activa siempre con
`quarkus.swagger-ui.always-include=true`; antes de copiar esa línea en un servicio real, decide si quieres publicar
esa información.

Las anotaciones agregan lo que el código no dice por sí solo:

```java
@Operation(summary = "Elimina un gasto")
@APIResponse(responseCode = "204", description = "Gasto eliminado")
@APIResponse(responseCode = "404", description = "El gasto no existe")
```

Hay dos formas de trabajar:

| | Primero el código | Primero el contrato |
|---|---|---|
| Se escribe antes | Java | El documento OpenAPI |
| Ventaja | Rapidez | Los equipos acuerdan y avanzan en paralelo |
| Riesgo | El contrato cambia sin querer | Mantener sincronizados contrato y código |

*Contract-first* compensa cuando varios equipos dependen de la misma API.

## Consumir otro servicio

El módulo `expense-client` llama a `expense-service`. En lugar de armar peticiones a mano, se declara una interfaz:

```java
@Path("/expenses")
@RegisterRestClient(configKey = "expense-service")
public interface ExpenseServiceClient {

    @GET
    Set<Expense> getAll();

    @POST
    Expense create(Expense expense);
}
```

Quarkus genera la implementación. Para usarla se combinan dos anotaciones:

```java
@Inject
@RestClient
ExpenseServiceClient service;
```

La dirección se configura fuera del código, con el `configKey`:

```properties
quarkus.rest-client.expense-service.url=http://localhost:8080
```

En un contenedor, esa dirección se cambia con `QUARKUS_REST_CLIENT_EXPENSE_SERVICE_URL`, como viste en el capítulo
01. Recuerda que **dentro de un contenedor, `localhost` es el propio contenedor**, no el otro servicio.

Una llamada remota parece una llamada a un método, pero no lo es: puede tardar, fallar o quedarse a medias. Todo
cliente necesita un tiempo límite, y el capítulo 15 añade el resto de protecciones.

## Empaquetar en un contenedor

```bash
mvn package
podman build -f src/main/docker/Dockerfile.jvm -t expense-service .
podman run --rm -p 8080:8080 expense-service
```

El `Dockerfile.jvm` generado copia primero las dependencias y después tu código. Como las dependencias cambian poco,
esa capa se reutiliza y las siguientes construcciones son más rápidas.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| 404 en una ruta que existe | Falta sumar el `@Path` de la clase o el del método |
| 415 al enviar JSON | Falta la cabecera `Content-Type: application/json` |
| El cliente falla solo dentro del contenedor | La URL apunta a `localhost` |
| Una lista en memoria pierde datos | Se reinició el servicio; hace falta persistencia |
| Errores raros con muchos usuarios | Una colección compartida que no admite concurrencia |

## Resumen

- La URL identifica el recurso; el verbo, la acción.
- La idempotencia determina qué se puede reintentar sin riesgo.
- El código de estado es parte del contrato.
- El recurso traduce HTTP; las reglas viven en el servicio.
- REST Client convierte una interfaz en llamadas HTTP, pero la red sigue ahí.

## Preguntas de repaso

1. Un cliente envía un `POST` para pagar y no recibe respuesta. ¿Por qué no debería repetirlo sin más?
2. ¿Qué código devolverías si falta un campo obligatorio? ¿Y si la base de datos no responde?
3. ¿Qué problema trae devolver directamente una clase interna en una API pública?
4. `expense-client` funciona en tu equipo, pero en un contenedor no encuentra a `expense-service`. ¿Qué revisas
   primero?

## Laboratorio

Sigue la guía [LAB 3: Quarkus REST](<../02-develop-rest-start/LAB 3 - QUARKUS REST.md>).

**Reto adicional:** haz que `POST` responda 201 con la cabecera `Location` y agrega `GET /expenses/{uuid}`, con 404
cuando el gasto no exista.
