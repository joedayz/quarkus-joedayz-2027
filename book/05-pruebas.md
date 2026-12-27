# Capítulo 05. Pruebas en Quarkus

> **Laboratorio:** [`05-demo-test-start`](../05-demo-test-start) ·
> **Solución:** [`05-demo-test-solution`](../05-demo-test-solution)

**Al terminar este capítulo podrás:**

- decidir qué tipo de prueba necesita cada situación;
- probar endpoints con `@QuarkusTest` y REST Assured;
- reemplazar dependencias con mocks y espías;
- probar contra una base de datos real en un contenedor;
- usar perfiles de prueba y pruebas continuas;
- verificar el artefacto que realmente se despliega.

## Qué probar y dónde

Una buena suite responde rápido y falla solo cuando algo está mal. La **pirámide de pruebas** ayuda a repartir el
esfuerzo:

| Nivel | Qué verifica | Velocidad | Cantidad |
|---|---|---|---|
| Unitaria | Una regla, sin framework | Milisegundos | Muchas |
| De componente | El servicio completo, con dependencias simuladas o en contenedor | Segundos | Bastantes |
| De extremo a extremo | Varios servicios reales | Minutos | Pocas |

En microservicios, el nivel intermedio gana importancia: gran parte del código traduce entre HTTP, JSON y base de
datos, y ahí es donde aparecen los errores. Quarkus lo hace barato porque arranca rápido y **una sola vez** para todas
las clases de prueba que comparten configuración.

No toda prueba necesita Quarkus. Si una clase solo calcula, pruébala con JUnit puro.

## La primera prueba

```java
@QuarkusTest
@TestHTTPEndpoint(ExpenseResource.class)
public class ExpenseCreationTest {

    @Test
    public void testCreateExpense() {
        given()
                .body(Expense.of("Test Expense", Expense.PaymentMethod.CASH, "1234"))
                .contentType(ContentType.JSON)
                .post();

        when()
                .get()
                .then()
                .statusCode(200)
                .body("size()", is(1))
                .body("[0].amount", is(1234.0F));
    }
}
```

- **`@QuarkusTest`** inicia la aplicación en el puerto 8081, distinto del de desarrollo.
- **`@TestHTTPEndpoint`** toma la ruta del recurso. Si cambia el `@Path`, la prueba sigue funcionando.
- **REST Assured** expresa la petición y las comprobaciones: *dado*, *cuando*, *entonces*.

La prueba también puede inyectar beans, porque corre en el mismo proceso que la aplicación:

```java
@Inject
ExpenseValidator validator;

@Test
public void testExpenseOverMaxAmountIsInvalid() {
    var expense = givenExpenseWithAmount(config.maxAmount().add(new BigDecimal("0.1")));
    assertFalse(validator.isValid(expense));
}
```

Observa que prueba el **límite**, no un valor cualquiera. Los errores de comparación (`>` en lugar de `>=`) viven en
los límites.

### Pruebas que no dependen entre sí

`CrudTest`, en el laboratorio, usa `@Order`: crea un gasto en un método y lo elimina en otro. Sirve para mostrar un
ciclo completo, pero tiene un costo: si falla la creación, fallan todas las siguientes, y no puedes ejecutar una sola.

En tus proyectos, haz que cada prueba **prepare sus propios datos** y no suponga que la base está vacía.

## Reemplazar dependencias

Hay casos difíciles de provocar de verdad: que un servicio externo responda con un riesgo alto o que esté caído. Para
eso se reemplaza la dependencia por un **mock**, un objeto que responde lo que le indiques.

| Necesitas reemplazar | Herramienta |
|---|---|
| Un bean propio | `@InjectMock` |
| Un cliente REST | `@InjectMock` y `@RestClient` |
| Métodos estáticos de una entidad Panache | `PanacheMock` |
| Nada, solo observar llamadas | `@InjectSpy` |
| Un bean en todas las pruebas | Una clase con `@Mock` en `src/test/java` |

### Un cliente REST

```java
@QuarkusTest
public class RestClientMockTest {

    @InjectMock
    @RestClient
    FraudScoreService fraudScoreService;

    @Test
    public void highFraudScoreReturns400() {
        Mockito.when(fraudScoreService.getByAmount(Mockito.anyDouble()))
                .thenReturn(new FraudScore(500));

        given()
                .body(generateExpenseJson("", "Expense 1", "CASH", 50000))
                .contentType(ContentType.JSON)
                .post("/expenses/score")
                .then().statusCode(400);
    }
}
```

La prueba no necesita que el servicio de fraude exista. Verifica **nuestra** decisión ante su respuesta.

### Una entidad Panache

`Expense.listAll()` es estático y Mockito no lo reemplaza por sí solo:

```java
PanacheMock.mock(Expense.class);
Mockito.when(Expense.listAll()).thenReturn(Collections.emptyList());
```

### Un espía

Un espía mantiene el comportamiento real y registra las llamadas:

```java
@InjectSpy
ExpenseService expenseService;

Mockito.verify(expenseService, Mockito.times(1)).list();
```

### No abuses de los mocks

Un mock repite lo que **tú crees** que hace la dependencia. Si te equivocas, la prueba pasa y producción falla.

- Úsalos para servicios de terceros y situaciones difíciles de provocar.
- No reemplaces la base de datos si puedes usar una real.
- Prefiere comprobar **resultados** antes que llamadas internas. Verificar cada llamada hace que la prueba se rompa
  con cualquier refactorización.

## Bases de datos reales en contenedores

Es habitual probar con H2 en memoria porque es rápida. El riesgo es que H2 no es PostgreSQL: difieren en tipos,
funciones y bloqueos, y hay consultas que pasan en una y fallan en la otra.

### Dev Services

Es la opción más simple. Con el driver y sin URL, Quarkus inicia el contenedor:

```properties
quarkus.datasource.devservices.image-name=postgres:17
```

### Testcontainers

Si necesitas más control, como un contenedor distinto para una clase concreta, puedes administrarlo tú. El laboratorio
define una anotación propia:

```java
@QuarkusTest
@TestHTTPEndpoint(AssociateResource.class)
@WithPostgresDB(name = "tc-test", username = "tc-user", password = "tc-pass")
public class AssociateResourceTest { ... }
```

Detrás hay una clase que inicia el contenedor y **devuelve la configuración** que usará la aplicación:

```java
@Override
public Map<String, String> start() {
    DATABASE.withDatabaseName(name).withUsername(username).withPassword(password).start();
    return Map.of(
            "quarkus.datasource.username", username,
            "quarkus.datasource.password", password,
            "quarkus.datasource.jdbc.url", DATABASE.getJdbcUrl());
}
```

Es la misma idea del capítulo 01: el código no cambia, cambia la configuración. El puerto es aleatorio, y así varias
ejecuciones no chocan entre sí.

**Criterio práctico:** empieza con Dev Services. Pasa a Testcontainers cuando necesites algo que no te ofrezca.

## Perfiles de prueba

Las pruebas usan el perfil `test`. Si un grupo necesita otra configuración, define un perfil propio:

```java
public class LowLimitProfile implements QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of("expense.max-amount", "10");
    }
}

@QuarkusTest
@TestProfile(LowLimitProfile.class)
class LowLimitTest { ... }
```

Cada perfil distinto **reinicia la aplicación**. Con muchos perfiles, la suite se vuelve lenta.

## Pruebas continuas

En modo dev, pulsa `r`. Quarkus ejecuta las pruebas afectadas por cada cambio, y sabes en segundos si rompiste algo. Es
una forma muy cómoda de escribir primero la prueba y después el código.

## Probar lo que se despliega

`@QuarkusTest` ejecuta las clases del proyecto, no el artefacto final. Para probar el JAR, el ejecutable nativo o el
contenedor existe `@QuarkusIntegrationTest`:

```java
@QuarkusIntegrationTest
public class ExpenseCreationIT extends ExpenseCreationTest { }
```

| | `@QuarkusTest` | `@QuarkusIntegrationTest` |
|---|---|---|
| Qué ejecuta | Clases del proyecto | El artefacto construido |
| `@Inject` y mocks | Sí | No: es otro proceso |
| Nombre de la clase | `*Test` | `*IT` |
| Fase de Maven | `test` | `integration-test` |

Los proyectos del curso omiten estas pruebas por defecto. Para ejecutarlas:

```bash
mvn verify -DskipITs=false
mvn verify -Dnative
```

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| Pasa sola y falla junto a las demás | Depende de datos que dejó otra prueba |
| El mock no tiene efecto | Falta `@RestClient` junto a `@InjectMock` |
| `Could not find a valid Docker environment` | Podman o Docker no está en ejecución |
| `is(40)` falla aunque se ve 40 | La respuesta es texto; compara con `is("40")` |
| La suite tarda cada vez más | Demasiados perfiles o recursos de prueba distintos |

## Resumen

- Prueba las reglas con JUnit y el servicio con `@QuarkusTest`.
- Cada prueba debe preparar sus datos.
- Usa mocks para lo externo y contenedores para la base de datos.
- Comprueba resultados, no la implementación.
- Verifica también el artefacto final.

## Preguntas de repaso

1. ¿Por qué una consulta puede pasar con H2 y fallar en producción?
2. ¿Qué diferencia hay entre `@InjectMock` y `@InjectSpy`?
3. ¿Por qué no puedes usar `@InjectMock` con `@QuarkusIntegrationTest`?
4. Una prueba verifica que se llamó tres veces a un método privado del diseño. ¿Qué problema tendrá?

## Laboratorio

Son tres guías:

- [LAB 6: Testing](<../05-demo-test-start/test-unit/expense-restful-service/LAB 6 - QUARKUS TESTING.md>)
- [LAB 7: Mock](<../05-demo-test-start/test-mock/expenses-service/LAB 7 - QUARKUS MOCK.md>)
- [LAB 8: Dev Services](<../05-demo-test-start/test-devservices/expense-service/LAB 8 - QUARKUS DEV SERVICES.md>)

**Reto adicional:** simula que el servicio de fraude lanza una excepción. ¿Qué código devuelve la API? ¿Es el adecuado?
