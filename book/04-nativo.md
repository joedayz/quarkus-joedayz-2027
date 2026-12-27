# Capítulo 04. Aplicaciones nativas y funciones

> **Laboratorio:** [`04-develop-native-start`](../04-develop-native-start) ·
> **Solución:** [`04-develop-native-solution`](../04-develop-native-solution)

**Al terminar este capítulo podrás:**

- explicar la diferencia entre compilación JIT y AOT;
- entender qué limita la compilación nativa y por qué;
- crear un ejecutable nativo y su imagen de contenedor;
- escribir una función con Funqy;
- decidir con datos entre nativo y JVM.

## JIT y AOT

En la **JVM**, tu código se distribuye como bytecode. Al principio se interpreta; mientras corre, el compilador
**JIT** (*just in time*) detecta las partes más usadas y las traduce a código máquina optimizado. Por eso una
aplicación Java mejora tras unos minutos de uso.

En la compilación **AOT** (*ahead of time*), todo se traduce antes de ejecutar. El resultado es un ejecutable que no
necesita una JVM instalada.

Medimos la función del laboratorio en ambas modalidades, en la misma máquina y dentro de contenedores:

| | JVM | Nativo |
|---|---:|---:|
| Tiempo de arranque | 1,1 s | 0,04 s |
| Memoria tras 200 peticiones | 138 MB | 50 MB |
| Tamaño de la imagen de contenedor | 439 MB | 85 MB |
| Tiempo de compilación | 5 s | 60 s |

> Tus cifras variarán según el equipo. Lo importante es la proporción.

Hay un dato que esta tabla no muestra: el **rendimiento sostenido**. El JIT optimiza con información real del uso,
así que un servicio con carga alta y constante suele atender más peticiones por segundo en la JVM.

## El mundo cerrado

`native-image` parte de `main` y sigue todas las llamadas para incluir solo lo alcanzable. Asume que **todo se conoce
al compilar**; es el *supuesto de mundo cerrado*.

Eso choca con partes dinámicas de Java:

| Técnica | Por qué es un problema |
|---|---|
| Reflexión | El nombre de la clase puede conocerse solo al ejecutar |
| Proxies dinámicos | Se crean clases en ejecución |
| Recursos del classpath | No se incluyen si nadie los declara |
| Serialización | Depende de reflexión |

Quarkus resuelve casi todo esto por ti, porque las extensiones registran lo necesario al compilar. Es otra ventaja de
adelantar el trabajo. Si una clase tuya se usa solo por reflexión, decláralo:

```java
@RegisterForReflection
public class LegacyReport { }
```

**Consecuencia práctica:** una prueba que pasa en la JVM no garantiza que funcione en nativo. Hay que probar el
ejecutable. Para eso existe `@QuarkusIntegrationTest`, que verás en el capítulo 05.

### GraalVM y Mandrel

**GraalVM** es la distribución que incluye `native-image`. **Mandrel** es una variante mantenida para Quarkus. Los
laboratorios usan Mandrel dentro de un contenedor, así que no necesitas instalar nada.

## Compilar un ejecutable nativo

```bash
mvn package -Dnative
```

El laboratorio configura la compilación en contenedor:

```properties
quarkus.native.container-build=true
quarkus.native.container-runtime=podman
quarkus.native.builder-image=quay.io/quarkus/ubi10-quarkus-mandrel-builder-image:jdk-25
```

Esta opción produce siempre un ejecutable **de Linux**, justo lo que necesita una imagen de contenedor. En macOS o
Windows no podrás ejecutarlo directamente.

La compilación es exigente: la del laboratorio llegó a usar 4 GB de memoria. Si el proceso termina de repente,
revisa primero cuánta memoria tiene asignada Podman o Docker.

> Con Podman 6 la compilación en contenedor puede fallar. La guía del laboratorio explica cómo hacerla en dos pasos.

### La imagen de contenedor

```bash
podman build -f src/main/docker/Dockerfile.native-micro -t expense-function .
```

`Dockerfile.native-micro` parte de una imagen mínima. La imagen base debe ser **compatible con la del compilador**:
si es más antigua, el ejecutable no arranca y muestra un error como `GLIBC_2.33 not found`.

## Funciones con Funqy

Una **función** se activa ante un evento, hace su trabajo y termina. La plataforma crea y elimina instancias según la
demanda, incluso hasta cero.

**Funqy** es una API de Quarkus para escribir funciones que no dependen de un proveedor:

```java
public class ExpenseFunctions {

    @Inject
    ExpenseRepository repository;

    @Funq
    public List<Expense> expenses() {
        return repository.all();
    }

    @Funq
    public void createExpense(Expense expense) {
        repository.add(expense);
    }
}
```

El código no menciona HTTP ni AWS. El adaptador se elige con una extensión: el laboratorio usa `quarkus-funqy-http`,
y para AWS Lambda existe `quarkus-funqy-amazon-lambda`.

Con HTTP, cada función se publica con el nombre del método: `/expenses` y `/createExpense`. Esa portabilidad tiene un
precio: no controlas rutas ni códigos de estado. Si los necesitas, usa Quarkus REST.

### El arranque en frío

Cuando no hay instancias disponibles, la primera petición espera a que arranque una. Es el **arranque en frío**, y es
donde 0,04 s frente a 1,1 s marca una diferencia real para el usuario.

Observa también que `ExpenseRepository` guarda los datos en memoria. En una función real se perderían al eliminar la
instancia, y dos instancias tendrían datos distintos. **Una función no debe guardar estado propio.**

## Cómo decidir

| Situación | Recomendación |
|---|---|
| Funciones y servicios que escalan a cero | Nativo |
| Muchas instancias pequeñas con poca memoria | Nativo |
| Carga alta y constante | JVM |
| Bibliotecas que dependen mucho de la reflexión | JVM |
| Necesitas compilar rápido o usar herramientas de diagnóstico de la JVM | JVM |
| No tienes claro qué limita a tu servicio | JVM, y mide |

La JVM es un buen punto de partida. Pasa a nativo cuando el arranque o la memoria sean un problema medido, no por
costumbre.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| El proceso termina con código 137 | Falta memoria para compilar |
| `ClassNotFoundException` solo en nativo | Falta registrar la clase para reflexión |
| `GLIBC_... not found` | La imagen base es más antigua que la del compilador |
| `cannot execute binary file` | Ejecutable de Linux en macOS o Windows |
| `Out of date version of GraalVM` | Quarkus 4.0.2.1 pide la 25.0.4 o superior |

## Resumen

- AOT cambia tiempo de compilación por arranque inmediato y menos memoria.
- El mundo cerrado exige declarar lo dinámico; Quarkus se ocupa de casi todo.
- Prueba siempre el ejecutable, no solo la versión JVM.
- Funqy separa la función del proveedor.
- Elige con mediciones.

## Preguntas de repaso

1. ¿Por qué una aplicación en la JVM puede superar a su versión nativa después de una hora de carga?
2. ¿Qué es el supuesto de mundo cerrado y qué técnica de Java lo complica más?
3. Compilaste en un contenedor desde macOS y el ejecutable no abre en tu equipo. ¿Es un error?
4. ¿Qué problema tendría `ExpenseRepository` en AWS Lambda?

## Laboratorio

Sigue la guía
[LAB 5: Quarkus Native](<../04-develop-native-start/expense-function/LAB 5 - QUARKUS NATIVE.md>).

**Reto adicional:** completa la tabla de mediciones con los datos de tu equipo y decide qué versión usarías para un
servicio que recibe 10 peticiones por hora.
