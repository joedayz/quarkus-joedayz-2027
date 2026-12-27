# Capítulo 12. Inicio de sesión único con OIDC

> **Laboratorio:** [`12-secure-sso-start`](../12-secure-sso-start) ·
> **Solución:** [`12-secure-sso-solution`](../12-secure-sso-solution)

**Al terminar este capítulo podrás:**

- explicar qué resuelven OAuth 2.0 y OpenID Connect;
- identificar los elementos de Keycloak: realm, cliente, usuario y rol;
- proteger un servicio con `quarkus-oidc`;
- configurar TLS con certificados propios;
- comparar Keycloak con Amazon Cognito.

## No construyas tu propio inicio de sesión

Guardar contraseñas, recuperar cuentas, pedir un segundo factor, detectar ataques: hacerlo bien es difícil, y hacerlo en
cada servicio, imposible. Un **servidor de identidad** lo centraliza. El usuario inicia sesión una vez y accede a todas
las aplicaciones: es el *single sign-on*, o SSO.

Tu servicio deja de ver contraseñas. Solo recibe tokens y los comprueba.

## OAuth 2.0 y OpenID Connect

- **OAuth 2.0** trata de *autorización*: cómo una aplicación obtiene permiso para acceder a algo en nombre del usuario.
- **OpenID Connect** (OIDC) añade *autenticación*: quién es el usuario.

Los participantes:

| Papel | En el laboratorio |
|---|---|
| Usuario | `user` o `superuser` |
| Cliente | La aplicación que pide el token |
| Servidor de autorización | Keycloak |
| Servidor de recursos | Nuestro servicio de gastos |

### Los flujos

| Flujo | Para qué |
|---|---|
| Authorization Code con PKCE | Aplicaciones web y móviles con usuarios |
| Client Credentials | Un servicio que llama a otro, sin usuario |
| Password | Solo pruebas. OAuth 2.1 lo elimina |

El laboratorio usa el flujo de contraseña en `get_token.sh` porque permite probar desde la terminal. **No lo uses en
una aplicación real**: obliga al usuario a entregar su contraseña a la aplicación, justo lo que OIDC quiere evitar.

### Tres tokens

- **Access token:** se envía a los servicios. Vida corta; en el laboratorio, 5 minutos.
- **ID token:** le dice a la *aplicación cliente* quién es el usuario. No se envía a los servicios.
- **Refresh token:** sirve para pedir otro *access token*.

## Keycloak

| Concepto | Qué es |
|---|---|
| Realm | Un espacio aislado de usuarios y configuración |
| Client | Una aplicación registrada |
| Role | Un permiso con nombre |
| User | Una persona, con sus credenciales y roles |

El archivo `realm.json` del laboratorio crea todo al iniciar. Guardar esta configuración junto al código permite repetir
el entorno en cualquier equipo. Los usuarios y secretos de ese archivo son solo para practicar.

## Proteger el servicio

```properties
quarkus.oidc.auth-server-url=http://localhost:8888/realms/quarkus
quarkus.oidc.client-id=backend-service
quarkus.oidc.credentials.secret=secret
```

Con la dirección del realm, Quarkus **descubre** el resto: consulta `/.well-known/openid-configuration`, donde figuran
las direcciones y las claves públicas. No hay que copiar claves a mano, y si Keycloak las rota, Quarkus obtiene las
nuevas.

La autorización usa las mismas anotaciones del capítulo 11:

```java
@GET
@RolesAllowed("read")
public List<Expense> list() { ... }

@POST
@Transactional
@RolesAllowed("modify")
public Expense create(Expense expense) { ... }
```

Esto respondió el servicio con los usuarios del laboratorio:

| | Sin token | `user` | `superuser` |
|---|---:|---:|---:|
| `GET /expense` | 401 | 200 | 200 |
| `POST /expense` | 401 | 403 | 200 |
| `DELETE /expense/{uuid}` | 401 | 403 | 200 |

Un token modificado en sus últimos caracteres obtuvo 401: la firma dejó de coincidir.

### Usar la identidad

```java
@Inject
SecurityIdentity identity;

identity.getPrincipal().getName();
identity.getRoles();
```

### ¿Servicio o aplicación web?

| `quarkus.oidc.application-type` | Si falta el token |
|---|---|
| `service` (por defecto) | Responde 401 |
| `web-app` | Redirige al inicio de sesión |

Una API usa `service`. Una aplicación que genera páginas, `web-app`.

## TLS

Los tokens viajan en cada petición. Quien intercepte uno puede usarlo hasta que caduque, así que en producción **todo va
por HTTPS**. El laboratorio usa HTTP solo porque todo ocurre en tu equipo.

Si tu servidor de identidad usa un certificado de una autoridad interna, regístralo en el TLS Registry:

```properties
quarkus.tls.identidad.trust-store.pem.certs=/certs/ca-interna.crt
quarkus.oidc.tls.tls-configuration-name=identidad
```

Encontrarás ejemplos antiguos con `quarkus.oidc.tls.verification=none`. Quarkus 4 eliminó esa propiedad. Desactivar la
verificación equivale a aceptar a cualquiera que diga ser tu servidor de identidad.

## Amazon Cognito

Si trabajas en AWS y no quieres operar Keycloak, Cognito ofrece un servicio administrado. Como ambos hablan OIDC, tu
código no cambia:

```properties
quarkus.oidc.auth-server-url=https://cognito-idp.us-east-1.amazonaws.com/us-east-1_XXXX
quarkus.oidc.client-id=...
quarkus.oidc.roles.role-claim-path="cognito:groups"
```

La tercera línea es necesaria porque Cognito envía los grupos en un claim con otro nombre.

| | Keycloak | Cognito |
|---|---|---|
| Operación | Tuya: actualizaciones, base de datos, alta disponibilidad | De AWS |
| Personalización | Muy amplia | Limitada |
| Costo | Infraestructura y tiempo | Por usuario activo |
| Dependencia del proveedor | No | Sí |

## Pruebas

Los tests no deberían necesitar un Keycloak en marcha para comprobar tus reglas. Con `quarkus-test-security` se simula la
identidad:

```java
@Test
@TestSecurity(user = "user", roles = "read")
void usersCannotCreate() {
    given().contentType(ContentType.JSON).body("{}")
            .post("/expense")
            .then().statusCode(403);
}
```

Reserva una prueba con Keycloak real, que Dev Services puede iniciar, para verificar la configuración.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| El servicio no conecta con Keycloak al arrancar | URL incorrecta o Keycloak todavía iniciando |
| 401 con un token válido | El emisor del token no coincide con `auth-server-url` |
| 403 con el rol asignado | El rol está en un claim que Quarkus no busca |
| Funciona en local y falla en contenedores | `localhost` en la URL de Keycloak |

El segundo caso es muy común con contenedores: el navegador obtiene el token en `localhost:8888`, y el servicio conoce a
Keycloak como `keycloak:8080`. El emisor no coincide. Usa el mismo nombre en ambos lados.

## Resumen

- Delega el inicio de sesión; tu servicio solo comprueba tokens.
- OAuth 2.0 autoriza; OIDC identifica.
- Con `auth-server-url`, Quarkus descubre claves y direcciones.
- HTTPS siempre, y nunca sin verificar el certificado.
- Cambiar de proveedor OIDC es, sobre todo, cambiar configuración.

## Preguntas de repaso

1. ¿Qué flujo usarías para un proceso nocturno que llama a tu API? ¿Y para una aplicación web?
2. ¿Por qué no se envía el *ID token* a los servicios?
3. ¿Qué ocurre con tu servicio cuando Keycloak rota sus claves?
4. ¿Qué riesgo tiene desactivar la verificación de certificados «solo por ahora»?

## Laboratorio

Sigue la guía [LAB 15: Secure SSO](../12-secure-sso-start/expense/LAB-15-QUARKUS-SECURE-SSO.md).

**Reto adicional:** espera 5 minutos y repite una petición con el mismo token. Después consigue otro usando el *refresh
token*.
