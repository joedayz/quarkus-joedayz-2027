# Capítulo 01. Configuración con MicroProfile Config

> **Laboratorio:** [`01-develop-config-start`](../01-develop-config-start) ·
> **Solución:** [`01-develop-config-solution`](../01-develop-config-solution)

**Al terminar este capítulo podrás:**

- explicar por qué la configuración debe vivir fuera del código;
- predecir qué valor gana cuando una propiedad está definida en varios lugares;
- leer configuración con `@ConfigProperty` y agruparla con `@ConfigMapping`;
- cambiar el comportamiento por entorno con perfiles;
- detectar errores de configuración al arrancar, y no en plena operación.

## El problema

El laboratorio parte de un validador de gastos con sus límites escritos en el código:

```java
private static final boolean DEBUG_ENABLED = true;
private static final int RANGE_HIGH = 1000;
private static final int RANGE_LOW = 250;
```

Funciona, pero cambiar un límite obliga a modificar el código, compilar, probar y volver a desplegar.
Además, si desarrollo y producción necesitan límites distintos, terminas con dos binarios diferentes,
y lo que probaste ya no es exactamente lo que despliegas.

La regla que resuelve esto es sencilla: **un solo artefacto y muchas configuraciones**. El artefacto se
construye una vez; lo que cambia entre entornos llega desde fuera. Es uno de los principios de la
metodología *Twelve-Factor App*.

Una pregunta ayuda a decidir qué externalizar: *¿este valor cambia entre entornos, o podría cambiar sin que
cambie la lógica?* Si la respuesta es sí, es configuración. La URL de una base de datos lo es. La fórmula de
un impuesto no, aunque su porcentaje sí podría serlo.

## Fuentes de configuración y precedencia

Quarkus lee la configuración de varias **fuentes**. Cada una tiene un número llamado *ordinal*. Para cada
propiedad, Quarkus busca desde el ordinal más alto hacia abajo y se queda con el primer valor que encuentra.

| Ordinal | Fuente | Uso habitual |
|--:|--------------------|------------|
| 400 | Propiedades del sistema (`-Dclave=valor`) | Pruebas puntuales |
| 300 | Variables de entorno | Contenedores y Kubernetes |
| 295 | Archivo `.env` en el directorio actual | Desarrollo local |
| 260 | `application.properties` en la carpeta `config/` | Servidores tradicionales |
| 250 | `application.properties` dentro del artefacto | Valores base |
| 100 | `microprofile-config.properties` | Bibliotecas portables |

Dicho de otro modo: **cuanto más cerca está la fuente de quien opera la aplicación, más prioridad tiene**.

Veámoslo con la solución del laboratorio. El archivo base define `expense.range-low = 64`, y el perfil `dev`
lo cambia a 500. Este es el resultado de validar el monto 255 al ir sumando fuentes:

| Qué se agrega | Rango efectivo | ¿255 es válido? |
|---|---|---|
| Solo el archivo base (perfil `prod`) | [64, 1024] | Sí |
| Perfil `dev` | [500, 1024] | No |
| `.env` con `EXPENSE_RANGE_LOW=600` | [600, 1024] | No |
| Variable de entorno `EXPENSE_RANGE_LOW=700` | [700, 1024] | No |
| `-Dexpense.range-low=800` | [800, 1024] | No |

El artefacto es siempre el mismo. Solo cambia lo que lo rodea.

### De propiedad a variable de entorno

Los sistemas operativos no suelen admitir puntos ni guiones en los nombres de variables. Por eso existe una
regla de conversión: cada carácter que no sea letra ni número se reemplaza por `_`, y todo pasa a mayúsculas.

```text
expense.range-low   →   EXPENSE_RANGE_LOW
```

## Leer un valor con `@ConfigProperty`

Es la forma estándar de MicroProfile, útil para uno o dos valores sueltos:

```java
@ConfigProperty(name = "debug-enabled", defaultValue = "false")
boolean debugEnabled;

@ConfigProperty(name = "range-high")
int targetRangeHigh;
```

Aquí ocurren tres cosas:

1. **Inyección.** Quarkus asigna el valor al crear el bean. La clase tiene que ser un bean CDI, por ejemplo
   con `@ApplicationScoped`.
2. **Conversión.** Toda configuración es texto en origen; Quarkus la convierte al tipo del campo. Hay
   conversores para números, booleanos, enumeraciones, `Duration`, listas y más.
3. **Obligatoriedad.** Sin `defaultValue`, la propiedad es obligatoria. Si falta, la aplicación no arranca.

El inconveniente aparece al crecer: los nombres quedan repartidos en cadenas de texto por muchas clases, y
nadie sabe con certeza qué se puede configurar.

## Agrupar propiedades con `@ConfigMapping`

`@ConfigMapping` reúne propiedades relacionadas en una interfaz:

```java
@ConfigMapping(prefix = "expense")
public interface ExpenseConfiguration {

    @WithDefault("false")
    boolean debugEnabled();

    Optional<String> debugMessage();

    int rangeHigh();

    int rangeLow();
}
```

Quarkus genera la implementación. El método `rangeHigh()` corresponde a `expense.range-high`: se une el
prefijo con el nombre del método, convertido de *camelCase* a *kebab-case*.

Se inyecta como cualquier otro bean:

```java
@ApplicationScoped
public class ExpenseValidator {

    @Inject
    ExpenseConfiguration config;

    public boolean isValidAmount(int amount) {
        if (config.debugEnabled()) {
            debugRanges();
        }
        return amount >= config.rangeLow() && amount <= config.rangeHigh();
    }
}
```

La interfaz funciona como un **contrato**: basta leerla para saber qué admite el módulo, con qué tipo y qué es
opcional.

| | `@ConfigProperty` | `@ConfigMapping` |
|---|---|---|
| Estándar | MicroProfile | SmallRye (incluido en Quarkus) |
| Ideal para | Uno o dos valores | Un grupo con el mismo prefijo |
| Nombres | Cadenas repetidas | Un prefijo y métodos |
| Propiedades mal escritas | Pasan inadvertidas | Se detectan al arrancar |

**Criterio práctico:** usa `@ConfigMapping` por defecto en tu propia configuración y deja `@ConfigProperty`
para valores aislados.

## Obligatorio, opcional y valores por defecto

Cada propiedad debería caer en uno de estos tres casos:

| Caso | Cómo se declara | Si falta el valor |
|---|---|---|
| Obligatoria | `int rangeHigh();` | La aplicación no arranca |
| Con valor por defecto | `@WithDefault("false") boolean debugEnabled();` | Usa el valor por defecto |
| Opcional | `Optional<String> debugMessage();` | Devuelve `Optional.empty()` |

Pon un valor por defecto solo cuando sea **seguro en cualquier entorno**. Una URL de base de datos con
`localhost` por defecto parece cómoda, pero en producción convierte un error claro («falta la URL») en uno
confuso («conexión rechazada»).

### Expresiones

Un valor puede construirse a partir de otros con `${...}`:

```properties
expense.range-high = 1024
expense.range-low = 64
expense.debug-message = Range of [${expense.range-low}, ${expense.range-high}]
```

La expresión se resuelve con los valores **finales**. Si una variable de entorno cambia `range-low`, el mensaje
también cambia. Puedes indicar un valor alternativo después de dos puntos: `${EXPENSE_MAX_AMOUNT:2000}`.

## Perfiles

Un **perfil** es un conjunto de valores para una situación concreta. Quarkus incluye tres:

| Perfil | Se activa con |
|---|---|
| `dev` | `mvn quarkus:dev` |
| `test` | La ejecución de pruebas |
| `prod` | El artefacto empaquetado |

Se usan anteponiendo `%perfil.` a la propiedad:

```properties
expense.range-low = 64
%dev.expense.range-low = 500
```

Para activar otro perfil, incluso uno propio como `stage`, define `quarkus.profile`:

```bash
java -Dquarkus.profile=stage -jar target/quarkus-app/quarkus-run.jar 255
QUARKUS_PROFILE=stage java -jar target/quarkus-app/quarkus-run.jar 255
```

El perfil **no** anula la precedencia entre fuentes. `%dev.expense.range-low` del archivo base pierde frente a
la variable `EXPENSE_RANGE_LOW`, porque la variable viene de una fuente con mayor ordinal.

## Configuración de build y de runtime

Quarkus adelanta a la compilación todo el trabajo posible. Por eso sus propiedades son de dos tipos:

- **De runtime:** se leen al arrancar, como `quarkus.http.port` o la URL del datasource.
- **De build:** quedan fijadas al compilar. En la documentación oficial llevan el icono de un candado. Dos
  ejemplos son `quarkus.datasource.db-kind` y `quarkus.http.root-path`.

Si intentas cambiar una propiedad de build al arrancar, Quarkus conserva el valor compilado y te avisa:

```text
WARN  Build time property cannot be changed at runtime:
 - quarkus.http.root-path is set to '/api' but it is build time fixed to '/'.
```

Las propiedades de tu aplicación, como las de `expense`, son de runtime.

## Secretos

Las contraseñas y los tokens también son configuración, pero requieren más cuidado:

- No los escribas en `application.properties`: ese archivo se versiona y viaja dentro del artefacto.
- El archivo `.env` es solo para desarrollo local. Agrégalo a `.gitignore`.
- En Kubernetes, usa un `Secret`; en AWS, Secrets Manager. El capítulo 14 trata el despliegue.
- No los imprimas en los logs, ni siquiera en modo depuración.

Si un secreto llegó a un commit, borrarlo en el siguiente no basta, porque sigue en el historial. **Rótalo**.

## Fallar pronto

Una buena configuración falla al arrancar, con un mensaje claro. Estos son errores reales del laboratorio.

**Falta una propiedad obligatoria:**

```text
Configuration validation failed:
  SRCFG00014: The config property expense.range-high is required
  but it could not be found in any config source
```

**El tipo no corresponde** (`EXPENSE_RANGE_LOW=abc`):

```text
  SRCFG00029: Expected an integer value, got "abc"
```

**Una propiedad mal escrita bajo el prefijo** (`expense.rango-bajo`):

```text
  SRCFG00050: expense.rango-bajo in PropertiesConfigSource[...]
  does not map to any root
```

El último solo es posible gracias a `@ConfigMapping`. Con `@ConfigProperty`, la errata se ignoraría y la
aplicación arrancaría con un valor que nadie pidió.

En Kubernetes esto tiene una ventaja directa: si la nueva versión no arranca, el despliegue gradual se detiene
y la versión anterior sigue atendiendo.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| Cambié `application.properties` y no pasa nada | Una variable de entorno o el `.env` tiene mayor prioridad |
| Funciona en local y falla en el contenedor | El valor solo existía en tu `.env` |
| La propiedad se ignora en producción | Está definida solo con el prefijo `%dev.` |
| `SRCFG00050` al arrancar | Hay una propiedad con el prefijo del mapping que la interfaz no declara |
| Un cambio no surte efecto y aparece un `WARN` | Es una propiedad de build; hay que recompilar |

## Resumen

- Construye un solo artefacto y configúralo desde fuera.
- Gana la fuente con mayor ordinal: sistema, entorno, `.env`, archivo externo y archivo interno.
- Usa `@ConfigMapping` para grupos y `@ConfigProperty` para valores aislados.
- Decide de forma explícita si cada propiedad es obligatoria, opcional o tiene un valor por defecto seguro.
- Los perfiles adaptan valores por entorno, sin saltarse la precedencia.
- Los secretos no van en el repositorio.

## Preguntas de repaso

1. `application.properties` define `expense.range-low = 64` y `%dev.expense.range-low = 500`. Existe además la
   variable `EXPENSE_RANGE_LOW=700`. ¿Qué valor se usa con `mvn quarkus:dev`? ¿Por qué?
2. ¿Qué variable de entorno corresponde a `payment.api.time-out`?
3. ¿Por qué puede ser peligroso dar un valor por defecto a la URL de una base de datos?
4. Un compañero define `QUARKUS_DATASOURCE_DB_KIND=mysql` al arrancar un artefacto compilado para PostgreSQL.
   ¿Qué ocurrirá?
5. ¿Qué ventaja da `@ConfigMapping` cuando alguien escribe mal el nombre de una propiedad?

Las respuestas están en el apéndice E.

## Laboratorio

Sigue la guía [LAB 2: Quarkus Config](<../01-develop-config-start/LAB 2 - QUARKUS CONFIG.md>). Antes de cada
paso, **predice** el rango que imprimirá la aplicación y luego compruébalo.

**Reto adicional:** agrega un perfil `stage` con un rango propio y una propiedad opcional
`expense.currency`. Verifica qué sucede si defines `expense.moneda` por error.
