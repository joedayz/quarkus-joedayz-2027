# Capítulo 13. Repaso de seguridad

> **Laboratorio:** [`13-secure-review-start`](../13-secure-review-start) ·
> **Solución:** [`13-secure-review-solution`](../13-secure-review-solution)

Proteges el servicio de ponentes que usa un dashboard web. Intervienen tres piezas, y cada una tiene un papel:

| Pieza | Puerto | Responsabilidad |
|---|---:|---|
| Keycloak | 8888 | Identifica al usuario y emite el token |
| `speaker-dashboard` | 9000 | Obtiene el token y lo envía |
| `speaker` | 8082 | Comprueba el token y los roles |

**Ocultar un botón en el dashboard no es seguridad.** Mejora la experiencia, pero cualquiera puede llamar a la API con
`curl`. La decisión se toma siempre en el servicio.

## CORS

El dashboard se sirve desde `localhost:9000` y llama a `localhost:8082`. Para el navegador son **orígenes** distintos, y
bloquea la respuesta salvo que el servicio lo permita:

```properties
quarkus.http.cors.enabled=true
quarkus.http.cors.origins=http://localhost:9000,http://localhost:8080
quarkus.http.cors.methods=GET,POST,PUT,DELETE,OPTIONS
quarkus.http.cors.headers=accept,authorization,content-type,x-requested-with
```

Esto respondió el servicio:

| Origen | Resultado |
|---|---|
| `http://localhost:9000` | 200, con `Access-Control-Allow-Origin` |
| `http://malo.com` | 403, `CORS Rejected - Invalid origin` |

Tres precisiones que ahorran confusiones:

- **CORS no autentica.** Protege a los usuarios de un navegador frente a páginas ajenas. Fuera del navegador, el origen
  se puede falsificar.
- **No uses `*`** en un servicio con credenciales. Quarkus lo advierte en el log.
- Antes de algunas peticiones, el navegador envía un `OPTIONS` de comprobación (*preflight*). Si el dashboard falla y
  `curl` funciona, revisa primero CORS.

## Probar cada rol

`@TestSecurity` permite recorrer todas las combinaciones sin Keycloak:

```java
@Test
@TestSecurity(user = "user", roles = {"read"})
public void testInsertUserUnauthorized() {
    given()
            .body(getSpeaker(false))
            .contentType(ContentType.JSON)
            .post("/speakers")
            .then()
            .statusCode(403);
}
```

Prueba sobre todo lo que **no** debe permitirse. Un test que solo comprueba que el administrador puede entrar seguiría
en verde aunque desapareciera toda la seguridad.

Para cada endpoint protegido, comprueba al menos tres casos: sin identidad (401), sin el rol (403) y con el rol (200).

## Lista de verificación de la Parte IV

- [ ] Distingo 401 de 403 y sé cuándo corresponde cada uno.
- [ ] Un endpoint nuevo sin anotaciones queda cerrado, no abierto.
- [ ] Compruebo que el dato pertenece al usuario, además de su rol.
- [ ] No hay claves ni secretos en el repositorio.
- [ ] Los *access tokens* duran minutos.
- [ ] Los orígenes CORS están enumerados, sin comodines.
- [ ] Los tests cubren los accesos que deben rechazarse.
- [ ] Todo el tráfico usa HTTPS fuera de mi equipo.

## Laboratorio

Sigue la guía
[LAB 16: Secure Review](../13-secure-review-start/quarkus-conference/LAB-16-QUARKUS-SECURE-REVIEW.md).

**Reto adicional:** agrega `DELETE /speakers/{uuid}` para el rol `delete`, empezando por los tres tests.
