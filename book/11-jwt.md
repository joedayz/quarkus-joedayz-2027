# Capítulo 11. Seguridad con JWT

> **Laboratorio:** [`11-secure-jwt-start`](../11-secure-jwt-start) ·
> **Solución:** [`11-secure-jwt-solution`](../11-secure-jwt-solution)

**Al terminar este capítulo podrás:**

- distinguir autenticación de autorización;
- leer un JWT y explicar qué garantiza su firma;
- emitir y validar tokens con SmallRye JWT;
- proteger endpoints por rol y por propietario;
- gestionar las claves con seguridad.

## Dos preguntas distintas

- **Autenticación:** ¿quién eres?
- **Autorización:** ¿qué puedes hacer?

La diferencia se ve en los códigos de estado del laboratorio:

| Petición a `/admin/expenses` | Código | Significado |
|---|---:|---|
| Sin token | 401 | No sé quién eres |
| Token de un usuario normal | 403 | Sé quién eres, y no puedes |
| Token de un administrador | 200 | Adelante |

## Por qué tokens

Con sesiones tradicionales, el servidor recuerda quién inició sesión. Con diez réplicas y veinte servicios, todos
tendrían que compartir esa memoria. Un **token** invierte el modelo: el cliente presenta en cada petición una
credencial que cualquier servicio puede comprobar por sí mismo.

## Anatomía de un JWT

Un JWT (*JSON Web Token*) son tres partes separadas por puntos: `cabecera.contenido.firma`.

El contenido incluye **claims**, afirmaciones sobre el usuario:

```json
{
  "iss": "https://example.com/joedayztraining",
  "sub": "joel",
  "upn": "joel@example.com",
  "aud": "expenses.example.com",
  "groups": ["USER"],
  "exp": 1798406778
}
```

| Claim | Significado |
|---|---|
| `iss` | Quién lo emitió |
| `sub`, `upn` | A quién identifica |
| `aud` | Para qué servicio es |
| `groups` | Sus roles, según MicroProfile JWT |
| `exp` | Cuándo caduca |

### Firmado no significa cifrado

Las dos primeras partes solo están codificadas en Base64. **Cualquiera puede leerlas**: nunca pongas contraseñas ni
datos sensibles.

Lo que aporta la firma es que nadie puede *modificarlas*. Se usa un par de claves:

- la **privada** firma, y solo la tiene el emisor;
- la **pública** verifica, y puede tenerla cualquiera.

Si un usuario cambia `USER` por `ADMIN`, la firma deja de coincidir y el token se rechaza con un 401.

## Emitir un token

```java
public static String generateJwtForRegularUser(String username) {
    return Jwt.issuer(ISSUER)
            .upn(username + "@example.com")
            .subject(username)
            .audience("expenses.example.com")
            .claim("locale", "en_US")
            .groups(new HashSet<>(List.of("USER")))
            .sign();
}
```

```properties
%prod.smallrye.jwt.sign.key.location = ${user.home}/DO378/secure-jwt/privateKey.pem
```

> El endpoint `/jwt/{username}` del laboratorio entrega un token a quien lo pida, sin contraseña. Sirve para practicar.
> En un sistema real, los tokens los emite un servidor de identidad, como verás en el capítulo 12.

## Validar un token

```properties
mp.jwt.verify.issuer = https://example.com/joedayztraining
%prod.mp.jwt.verify.publickey.location = ${user.home}/DO378/secure-jwt/publicKey.pem
```

Con esto, Quarkus comprueba en cada petición la firma, el emisor y la caducidad. El cliente envía el token así:

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/user/expenses
```

Si varios servicios comparten el emisor, comprueba también la audiencia con `mp.jwt.verify.audiences`. Si no, un token
creado para otro servicio serviría en el tuyo.

## Autorizar

```java
@Path("/admin")
@RolesAllowed("ADMIN")
public class AdminResource { ... }
```

| Anotación | Quién entra |
|---|---|
| `@RolesAllowed("ADMIN")` | Quien tenga ese rol |
| `@Authenticated` | Cualquier usuario identificado |
| `@PermitAll` | Todos |
| `@DenyAll` | Nadie |

Un endpoint sin anotación queda **abierto**. Es más seguro invertir la regla para que un olvido no exponga datos:

```properties
quarkus.security.jaxrs.deny-unannotated-endpoints=true
```

### El rol no basta

`@RolesAllowed("USER")` permite que cualquier usuario llame al endpoint. No impide que Joel vea los gastos de Patricia.
Para eso hay que filtrar por la identidad del token:

```java
@GET
@Path("/expenses")
public List<Expense> listUserExpenses(SecurityContext context) {
    return expenses.listByOwner(context.getUserPrincipal().getName());
}
```

El nombre sale del **token**, no de un parámetro de la petición. Si el servicio aceptara `?username=patricia`, cualquiera
podría cambiarlo. Este fallo, el control de acceso por objeto, encabeza la lista de riesgos de API de OWASP.

## Caducidad y claves

Un JWT es válido hasta que caduca, y **no se puede revocar** con facilidad. Por eso su vida debe ser corta, de minutos.
SmallRye JWT usa 5 minutos si no indicas otra cosa. Para no pedir la contraseña cada vez, el servidor de identidad
entrega además un *refresh token*.

Sobre las claves:

- La clave privada nunca va en el repositorio ni en la imagen de contenedor.
- Usa claves distintas en cada entorno.
- **Rótalas** periódicamente. Durante el cambio, los servicios deben aceptar la clave antigua y la nueva; por eso cada
  clave lleva un identificador (`kid`).

En el laboratorio, los tests usan un par de claves temporal que genera Quarkus. Así funcionan en cualquier equipo sin
compartir archivos.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| 401 con un token recién emitido | El emisor o la clave pública no coinciden |
| 401 pasado un rato | El token caducó |
| 403 con el usuario correcto | El rol no está en `groups` |
| `SRJWT05021: Please set 'smallrye.jwt.sign.key.location'` | Falta la clave privada en ese perfil |
| Todo queda abierto | Faltan las anotaciones de autorización |

## Resumen

- 401 es *no sé quién eres*; 403, *no puedes*.
- La firma impide modificar el token, no leerlo.
- Comprueba emisor, caducidad y audiencia.
- El rol abre la puerta; el propietario del dato también se comprueba.
- Tokens de vida corta y claves que rotan.

## Preguntas de repaso

1. ¿Puede un usuario ver qué roles tiene su token? ¿Puede cambiarlos?
2. ¿Qué código corresponde a un token caducado? ¿Y a uno válido sin el rol necesario?
3. ¿Qué error de seguridad hay en `GET /expenses?username=joel`, protegido con `@RolesAllowed("USER")`?
4. Despides a un empleado que tiene un token válido por 24 horas. ¿Qué problema tienes?

## Laboratorio

Sigue la guía [LAB 14: Secure JWT](<../11-secure-jwt-start/expenses/LAB 14 - QUARKUS SECURE JWT.md>).

**Reto adicional:** pega un token en un decodificador **local**, cambia un rol y comprueba qué responde el servicio. No
pegues tokens reales en páginas públicas.
