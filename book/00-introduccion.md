# Capítulo 00. Introducción a Quarkus y al entorno de trabajo

> **Laboratorio:** [`00-start-setup`](../00-start-setup)

**Al terminar este capítulo podrás:**

- explicar cuándo conviene dividir un sistema en microservicios y cuándo no;
- describir qué hace diferente a Quarkus;
- distinguir entre extensión, plataforma y especificación;
- preparar tu equipo y crear tu primer servicio;
- aprovechar el modo de desarrollo.

## Del monolito a los microservicios

Un **monolito** es una aplicación que se construye y despliega como una sola unidad. No es un error de diseño:
es la forma más simple de empezar, y muchas empresas viven bien con ella. Los problemas llegan con el tamaño,
cuando muchos equipos tocan el mismo código y un cambio pequeño obliga a desplegar todo.

Un **microservicio** es un servicio que se despliega de forma independiente y se ocupa de una parte concreta del
negocio. La palabra clave es *independiente*, no *pequeño*.

| | Se gana | Se paga |
|---|---|---|
| Despliegue | Cada equipo publica a su ritmo | Más pipelines y versiones que coordinar |
| Escalado | Se escala solo lo que lo necesita | Más infraestructura |
| Fallos | Un servicio puede caer sin arrastrar al resto | La red falla, y hay que preverlo |
| Datos | Cada servicio elige su base de datos | Se pierden las transacciones globales |
| Diagnóstico | Servicios más fáciles de entender | Un error puede cruzar cinco servicios |

La columna de la derecha explica buena parte de este libro: tolerancia a fallos (capítulo 15), eventos
(capítulo 09) y trazas (capítulo 20) existen para pagar esos costos.

**Criterio práctico:** si un solo equipo mantiene el sistema y puede desplegarlo sin fricción, un monolito bien
modularizado suele ser la mejor opción.

## Qué es Quarkus

Quarkus es un framework de Java para construir servicios que arrancan rápido y consumen poca memoria, dos
cualidades muy valiosas en contenedores.

### El trabajo se adelanta a la compilación

Un framework tradicional hace mucho trabajo cada vez que arranca: recorre las clases, lee anotaciones, procesa la
configuración y crea proxies. Quarkus hace casi todo eso **una sola vez, al compilar**.

| Tarea | Framework tradicional | Quarkus |
|---|---|---|
| Buscar clases y anotaciones | En cada arranque | Al compilar |
| Resolver la inyección de dependencias | En cada arranque | Al compilar |
| Detectar una dependencia sin resolver | Al arrancar | Al compilar |
| Abrir puertos y conexiones | Al arrancar | Al arrancar |

Las consecuencias son visibles. El servicio de gastos del capítulo 02 arranca en menos de medio segundo:

```text
expense-service 1.0.0-SNAPSHOT on JVM (powered by Quarkus 4.0.2.1)
started in 0.356s. Listening on: http://0.0.0.0:8080
```

Hay una segunda ventaja: muchos errores aparecen al compilar, no en producción. Y también una contrapartida que ya
conocerás en el capítulo 01: algunas propiedades quedan fijadas en la compilación.

## El ecosistema

Tres conceptos se confunden a menudo.

**Extensión.** Es una biblioteca adaptada a Quarkus. Además de código, incluye el trabajo que se hace al compilar.
Por eso se usa `quarkus-hibernate-orm` y no la dependencia de Hibernate directamente.

**Plataforma.** Es el conjunto de versiones que se probaron juntas. Se importa como BOM en el `pom.xml`:

```xml
<dependency>
    <groupId>io.quarkus.platform</groupId>
    <artifactId>quarkus-bom</artifactId>
    <version>4.0.2.1</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>
```

Gracias a él, las extensiones se declaran **sin versión**. Actualizar Quarkus consiste, en buena medida, en cambiar
ese número.

**Especificación.** Es un contrato que varias implementaciones pueden cumplir. Quarkus se apoya en dos familias:

| Familia | Ejemplos en este libro |
|---|---|
| Jakarta EE | CDI (`@Inject`), REST (`@Path`), Persistence (`@Entity`) |
| MicroProfile | Config, Fault Tolerance, Health, JWT |

Aprender la especificación tiene premio: ese conocimiento sirve también fuera de Quarkus.

### Inyección de dependencias en un minuto

CDI crea y conecta los objetos por ti. Marcas una clase como *bean* y la pides donde la necesitas:

```java
@ApplicationScoped
public class ExpenseService { }

public class ExpenseResource {
    @Inject
    ExpenseService service;
}
```

`@ApplicationScoped` indica que habrá una sola instancia para toda la aplicación. Como la comparten todas las
peticiones, **no guardes en ella datos de una petición concreta**.

## Preparar el entorno

| Herramienta | Versión | Para qué |
|---|---|---|
| JDK | 25 | Compilar y ejecutar |
| Maven | 3.9 o superior | Construir (cada proyecto suele incluir `mvnw`) |
| Podman o Docker | Reciente | Bases de datos, Kafka y Keycloak de los laboratorios |
| Un IDE | El que prefieras | Con soporte para Java |

Comprueba la instalación:

```bash
java -version
mvn -version
podman info
```

Fíjate en que `mvn -version` muestre también Java 25. Maven usa el JDK de `JAVA_HOME`, que puede ser distinto del
que responde al comando `java`.

## Tu primer proyecto

```bash
mvn io.quarkus:quarkus-maven-plugin:4.0.2.1:create \
  -DprojectGroupId=com.joedayz.training \
  -DprojectArtifactId=tenther \
  -DplatformVersion=4.0.2.1 \
  -Dextensions="quarkus-rest"
```

El resultado es un proyecto Maven normal:

| Ruta | Contenido |
|---|---|
| `src/main/java` | Código de la aplicación |
| `src/main/resources/application.properties` | Configuración |
| `src/main/docker` | Dockerfiles para JVM y nativo |
| `src/test/java` | Pruebas |

### El modo de desarrollo

```bash
mvn quarkus:dev
```

Este comando será tu compañero durante todo el curso. Ofrece:

- **Live reload.** Guarda un cambio, envía una petición y Quarkus recompila antes de responder.
- **Dev UI.** En `http://localhost:8080/q/dev` ves las extensiones, la configuración y los beans.
- **Dev Services.** Si necesitas una base de datos y no la configuraste, Quarkus inicia una en un contenedor.
- **Pruebas continuas.** Pulsa `r` y las pruebas se ejecutan con cada cambio.

El modo dev es solo para tu equipo. En cualquier otro entorno se ejecuta el artefacto empaquetado:

```bash
mvn package
java -jar target/quarkus-app/quarkus-run.jar
```

La carpeta `quarkus-app` se despliega **completa**: `quarkus-run.jar` es pequeño porque las dependencias están en
las carpetas vecinas.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| `release version 25 not supported` | Maven usa un JDK más antiguo; revisa `JAVA_HOME` |
| `Port 8080 already in use` | Otra aplicación ocupa el puerto |
| Dev Services no inicia | Podman o Docker no está en ejecución |
| Copié `quarkus-run.jar` y no arranca | Falta el resto de la carpeta `quarkus-app` |

## Resumen

- Los microservicios dan independencia a cambio de complejidad operativa.
- Quarkus adelanta trabajo a la compilación para arrancar rápido y gastar menos memoria.
- Las extensiones se declaran sin versión porque la plataforma las fija.
- El modo dev reúne recarga, Dev UI, Dev Services y pruebas continuas.

## Preguntas de repaso

1. ¿Qué diferencia hay entre un servicio *pequeño* y uno *independiente*? ¿Cuál importa más?
2. ¿Qué tareas adelanta Quarkus a la compilación? Menciona una ventaja que no sea la velocidad.
3. ¿Por qué las extensiones no llevan número de versión en el `pom.xml`?
4. ¿Por qué es un error guardar el usuario actual en un campo de un bean `@ApplicationScoped`?

## Laboratorio

Sigue la guía [LAB 1: Setup](<../00-start-setup/LAB 1 - QUARKUS SETUP.md>).

**Reto adicional:** con la aplicación en modo dev, pulsa `r`, cambia el multiplicador del endpoint y observa cómo
falla la prueba antes de que abras el navegador.
