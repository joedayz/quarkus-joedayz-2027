# Capítulo 30. Proyecto final: Smart City

> **Laboratorio:** [`comprehensive-review-start`](../comprehensive-review-start) ·
> **Solución:** [`comprehensive-review-solution`](../comprehensive-review-solution)

Una ciudad quiere cerrar sus parques de forma automática cuando hay una alerta meteorológica grave. Construirás el
servicio `parks` e integrarás todas las piezas del libro.

## Arquitectura

| Componente | Puerto | Papel | ¿Lo construyes? |
|---|---:|---|---|
| `parks` | 8080 | Gestiona los parques y decide si cierran | **Sí** |
| `weather` | 8090 | Informa de las alertas | No, se entrega |
| `parks-dashboard` | 9000 | Interfaz web | No, se entrega |
| Kafka | 9092 | Transporta las alertas | Contenedor |
| PostgreSQL | 5432 | Guarda los parques | Dev Services |

`parks` se entera de una alerta por **dos caminos**:

- **Pregunta:** `POST /parks/{id}/weathercheck` consulta a `weather` por REST.
- **Escucha:** `weather` publica cada alerta en Kafka y `parks` reacciona.

¿Por qué ambos? El segundo es inmediato y no acopla los servicios. El primero permite comprobar un parque concreto cuando
haga falta. Compáralos mientras los construyes.

### La regla de negocio

Un parque se cierra si la alerta es **Orange** o **Red** *y* es de tipo **Storm, Rain, Snow o Wind**. Una alerta roja por
temperatura no lo cierra. En cualquier otro caso, el parque queda abierto.

## Etapas

| Etapa | Entrega | Capítulos |
|---|---|---|
| 1 | Entidad, datos y `GET /parks` | 02 y 03 |
| 2 | OpenAPI y CORS | 02 y 13 |
| 3 | Cliente de `weather` y `weathercheck` | 02 y 07 |
| 4 | `PUT /parks` solo para `Admin` | 11 |
| 5 | Timeout y fallback | 15 |
| 6 | Alertas por Kafka | 09 |
| 7 | Métrica `parksAffected` | 19 |
| 8 | Pruebas | 05 |

Al terminar cada etapa, comprueba que todo lo anterior sigue funcionando y haz un commit.

## Donde más se tropieza

### Mezclar asíncrono con una base de datos bloqueante

`weathercheck` llama a `weather` de forma asíncrona y después guarda con Hibernate, que bloquea. Hacen falta dos ajustes:

```java
@POST
@Path("/{id}/weathercheck")
@Blocking
@Transactional
public Uni<Void> checkWeather(Long id) { ... }
```

```java
return weatherService.getWarningsByCity(park.city)
        .emitOn(Infrastructure.getDefaultWorkerPool())
        .onItem().invoke(warnings -> { ... })
        .replaceWithVoid();
```

Sin `@Blocking`, la transacción falla porque un método que devuelve `Uni` se ejecuta en el event loop. Sin `emitOn`, falla
la escritura, porque la respuesta de `weather` llega a ese mismo hilo.

### Un fallback que esconde errores

El segundo caso es traicionero. El endpoint tiene esta protección:

```java
@Fallback(fallbackMethod = "assumeNoWarnings")
```

Pensada para cuando `weather` no responde, también captura **cualquier otro fallo**, incluido un error propio. El endpoint
responde 204, todo parece correcto y el parque puede seguir abierto en plena tormenta.

La primera versión de la solución de este libro tenía exactamente ese error. Dos formas de evitarlo:

- limitar el fallback con `applyOn` a los fallos de comunicación;
- escribir un test que compruebe **el estado del parque**, no el código de la respuesta.

Piensa además si suponer «no hay alertas» es prudente. En un sistema de seguridad, quizá sea mejor mantener el estado
anterior y avisar a una persona.

### Claves en el repositorio

En dev y test, Quarkus genera un par de claves temporal. En producción llegan por variables de entorno. No las incluyas en
el proyecto.

## Rúbrica

| Criterio | Puntos | Qué se espera |
|---|---:|---|
| Funcionalidad | 25 | Las ocho etapas completas |
| Pruebas | 20 | Cubren el cierre, los permisos y la caída de `weather` |
| Resiliencia | 15 | El servicio sigue siendo útil sin `weather` |
| Seguridad | 15 | 401 y 403 correctos; sin secretos en el repositorio |
| Observabilidad | 10 | Métrica de negocio, health y logs con sentido |
| Diseño de la API | 10 | Códigos de estado, OpenAPI |
| Presentación | 5 | README claro y commits por etapa |

Los puntos de pruebas y resiliencia solo cuentan si se **demuestran**: detén `weather` durante la presentación.

## Demostración sugerida

1. Muestra los parques en el dashboard.
2. Intenta cerrar uno sin iniciar sesión, y después como administrador.
3. Simula alertas y observa cómo cambian los parques.
4. Detén `weather` y llama a `weathercheck`. Explica qué ve el usuario.
5. Enseña `parksAffected` en `/q/metrics`.

## Antes de entregar

- [ ] `mvn verify` termina bien desde un clon limpio del repositorio.
- [ ] Un parque se cierra con lluvia roja y no con temperatura roja.
- [ ] `PUT /parks` responde 401 sin token.
- [ ] Con `weather` caído, el servicio responde en un tiempo razonable.
- [ ] No hay avisos de propiedades desconocidas al arrancar.
- [ ] No hay claves ni contraseñas en el historial de git.

## Extensión opcional: un asistente

Tras la Parte VIII, agrega un asistente que responda preguntas como *«¿qué parques de Barcelona están abiertos y por
qué?»*. Usa los datos del servicio como herramientas y mantén esta regla: **el asistente informa, no cierra parques**.

## Guía

Sigue la [guía del proyecto final](../comprehensive-review-start/LAB-PROYECTO-FINAL.md).
