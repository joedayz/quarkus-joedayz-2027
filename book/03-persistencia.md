# Capítulo 03. Persistencia con Hibernate ORM y Panache

> **Laboratorio:** [`03-develop-persist-start`](../03-develop-persist-start) ·
> **Solución:** [`03-develop-persist-solution`](../03-develop-persist-solution)

**Al terminar este capítulo podrás:**

- convertir clases en entidades y entender cuándo se guardan sus cambios;
- elegir entre los patrones Active Record y Repository;
- modelar relaciones sin provocar consultas innecesarias;
- delimitar transacciones;
- paginar, ordenar y validar;
- pasar de una base de datos de desarrollo a una de producción.

## Entidades y contexto de persistencia

En el capítulo 02 los gastos vivían en memoria y desaparecían al reiniciar. Para conservarlos hace falta una base
de datos, y alguien que traduzca entre objetos y tablas. Ese trabajo lo hace **Hibernate ORM**, que implementa la
especificación **Jakarta Persistence** (JPA).

Una **entidad** es una clase cuyos objetos corresponden a filas:

```java
@Entity
public class Expense extends PanacheEntity {
    public UUID uuid;
    public String name;
    public LocalDateTime creationDate;
    public PaymentMethod paymentMethod;
    public BigDecimal amount;
}
```

`PanacheEntity` aporta el identificador `id`. Los importes usan `BigDecimal` porque `double` no representa con
exactitud valores como 0,10.

### Cuándo se guarda un cambio

Dentro de una transacción, Hibernate mantiene un **contexto de persistencia**: recuerda las entidades que cargó y
compara su estado al terminar. Si una cambió, genera el `UPDATE` sin que se lo pidas.

| Estado | Qué significa |
|---|---|
| Nueva | Creada con `new`; la base de datos no la conoce |
| Gestionada | Cargada o persistida en esta transacción; sus cambios se guardan |
| Separada | La transacción terminó; sus cambios ya no se guardan |

Esto explica dos sorpresas habituales: cambios que se guardan sin llamar a ningún método, y cambios que se pierden
porque la entidad ya estaba separada.

## Panache: dos formas de trabajar

Panache simplifica las operaciones habituales. Admite dos estilos.

**Active Record.** La entidad sabe guardarse y buscarse:

```java
Expense.findById(1L);
Expense.list("paymentMethod", PaymentMethod.CASH);
expense.persist();
```

**Repository.** El acceso a datos vive en una clase aparte:

```java
@ApplicationScoped
public class ExpenseRepository implements PanacheRepository<Expense> {
    public List<Expense> findByMethod(PaymentMethod method) {
        return list("paymentMethod", method);
    }
}
```

| | Active Record | Repository |
|---|---|---|
| Código | Mínimo | Una clase más por entidad |
| Dependencia de la base de datos | Dentro de la entidad | Aislada |
| Reemplazarlo en pruebas | Con Panache Mock | Con cualquier mock |
| Conviene en | Servicios pequeños | Dominios con más reglas |

El laboratorio usa Active Record. Ninguno es superior en general; lo que perjudica es mezclar ambos sin criterio.

> Quarkus 4 incorpora además **Quarkus Data**, que combina Panache con los repositorios de Jakarta Data. Lo verás
> en el capítulo 25. Panache sigue funcionando.

### Consultas con parámetros

```java
Expense.list("name = ?1 and amount > ?2", name, minimum);
```

Nunca construyas consultas concatenando texto recibido del usuario. Los parámetros evitan la **inyección SQL**. Lo
mismo vale para el orden: no se puede parametrizar, así que compara el valor recibido con una lista de campos
permitidos.

## Relaciones

Un asociado tiene muchos gastos:

```java
@Entity
public class Associate extends PanacheEntity {
    @OneToMany(mappedBy = "associate", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    public List<Expense> expenses = new ArrayList<>();
}

@Entity
public class Expense extends PanacheEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "associate_id")
    public Associate associate;
}
```

- **`mappedBy`** indica quién es el dueño: la columna `associate_id` está en la tabla de gastos.
- **`cascade`** propaga operaciones. Con `ALL`, eliminar un asociado elimina sus gastos. Úsalo solo si los hijos no
  tienen sentido sin el padre.
- **`fetch`** decide cuándo se carga la relación. `LAZY` espera a que la uses. `@ManyToOne` es `EAGER` si no indicas
  nada, así que conviene declararlo.

### El problema N+1

Imagina que recorres 100 asociados y muestras cuántos gastos tiene cada uno. Con `LAZY`, Hibernate ejecuta una
consulta para los asociados y **una más por cada uno**: 101 en total. En desarrollo, con tres filas, no se nota.

La solución es pedir los datos juntos cuando sabes que los necesitas:

```java
Associate.list("select distinct a from Associate a left join fetch a.expenses");
```

Para detectarlo, activa `quarkus.hibernate-orm.log.sql=true` en desarrollo y **cuenta las consultas**.

### Relaciones y JSON

Si un asociado incluye sus gastos y cada gasto incluye a su asociado, la conversión a JSON no termina nunca. El
laboratorio lo evita con `@JsonbTransient`, que excluye el campo, y expone solo `associateId`. La alternativa es
devolver tipos propios de la API, como en el capítulo 02.

## Transacciones

Una transacción agrupa operaciones que deben cumplirse **todas o ninguna**:

```java
@POST
@Transactional
public Expense create(Expense expense) {
    Expense newExpense = Expense.of(expense.name, expense.paymentMethod,
            expense.amount.toString(), expense.associateId);
    newExpense.persist();
    return newExpense;
}
```

- Si el método termina bien, se confirma (*commit*).
- Si lanza una excepción no comprobada, se revierte (*rollback*).
- Las excepciones comprobadas **no** revierten, salvo que lo indiques con `rollbackOn`.

Dos reglas evitan la mayoría de los problemas:

1. **Mantén las transacciones cortas.** Mientras una está abierta, ocupa una conexión del pool.
2. **No llames a otros servicios dentro de una.** Si el servicio remoto tarda 5 segundos, la conexión queda retenida
   ese tiempo. Además, un *rollback* no deshace lo que ya hizo el otro servicio.

## Paginación, orden y validación

Un listado sin límite funciona hasta que la tabla crece. El laboratorio pagina:

```java
return Expense.findAll(Sort.by("amount").and("associateId"))
        .page(Page.of(pageNum - 1, pageSize))
        .list();
```

En la base de datos solo se leen las filas de esa página:

```sql
select ... from Expense e1_0
order by e1_0.amount, e1_0.associate_id
offset ? rows fetch first ? rows only
```

Un orden estable importa: sin él, una fila puede repetirse en dos páginas. Pon también un máximo a `pageSize`, o un
cliente podrá pedir un millón de filas.

La validación se declara en el modelo y se activa con `@Valid`:

```java
public class Expense extends PanacheEntity {
    @NotBlank
    public String name;

    @NotNull @Positive
    public BigDecimal amount;
}

@POST
@Transactional
public Expense create(@Valid Expense expense) { ... }
```

Con `quarkus-hibernate-validator`, un dato inválido recibe un 400 antes de entrar a tu método.

La solución del laboratorio deja un caso para mejorar: si `associateId` no existe, el servicio responde **500**. El
error es del cliente, así que debería ser un 4xx. Es el reto al final del capítulo.

## De desarrollo a producción

### Dev Services

Con el driver de PostgreSQL y sin URL configurada, Quarkus inicia un contenedor en los modos dev y test:

```properties
quarkus.datasource.devservices.image-name=postgres:17
```

Usa la **misma versión mayor** que en producción. Quarkus 4 asume PostgreSQL 16 o superior.

### El esquema

```properties
quarkus.hibernate-orm.schema-management.strategy=drop-and-create
```

| Estrategia | Qué hace | Dónde |
|---|---|---|
| `drop-and-create` | Borra y crea las tablas | Desarrollo y pruebas |
| `update` | Intenta ajustar lo existente | Experimentos |
| `validate` | Comprueba que coincidan | Producción |
| `none` | Nada | Producción |

`drop-and-create` en producción **borra los datos en cada arranque**. En el laboratorio aparece sin perfil para
simplificar; en un proyecto real, limítalo con `%dev` y `%test`. En producción, los cambios del esquema se gestionan
con migraciones versionadas, por ejemplo con Flyway.

El archivo `import.sql` carga datos iniciales solo en dev y test. Si ejecutas el artefacto empaquetado, la lista
aparecerá vacía.

### PostgreSQL en AWS RDS

Para el código no cambia nada; solo la configuración, que llega desde fuera:

| Variable | Valor |
|------------------------------------|------------------------------------|
| `QUARKUS_DATASOURCE_JDBC_URL` | `jdbc:postgresql://HOST:5432/expenses?sslmode=require` |
| `QUARKUS_DATASOURCE_USERNAME` | El usuario de la aplicación |
| `QUARKUS_DATASOURCE_PASSWORD` | La contraseña, tomada de Secrets Manager |

`HOST` es el *endpoint* que muestra la consola de RDS.

Tres precauciones: exige TLS, guarda la contraseña en Secrets Manager y no dejes la base accesible desde internet.
Vigila también el número de conexiones: **10 réplicas con un pool de 20 suman 200**, y la base tiene un límite.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| `Transaction is not active` | Falta `@Transactional` |
| `LazyInitializationException` | Se accede a una relación `LAZY` fuera de la transacción |
| Mucha lentitud solo con datos reales | Problema N+1 o listado sin paginar |
| La lista está vacía al ejecutar el JAR | `import.sql` solo se carga en dev y test |
| Falla al arrancar por la versión de la base | PostgreSQL anterior a la 16 |

## Resumen

- Dentro de una transacción, los cambios en una entidad gestionada se guardan solos.
- Active Record es más breve; Repository aísla mejor.
- Declara `LAZY` y pide las relaciones cuando las necesites.
- Las transacciones deben ser cortas y no incluir llamadas remotas.
- Todo listado necesita un límite.
- `drop-and-create` nunca debe llegar a producción.

## Preguntas de repaso

1. Modificas una entidad dentro de un método `@Transactional` y no llamas a `persist()`. ¿Se guarda el cambio?
2. Un listado de 50 asociados ejecuta 51 consultas. ¿Qué ocurre y cómo lo corriges?
3. ¿Por qué no conviene llamar a un servicio de pagos dentro de una transacción?
4. Tienes 8 réplicas y la base admite 100 conexiones. ¿Qué tamaño máximo de pool usarías?

## Laboratorio

Sigue la guía
[LAB 4: Quarkus Persistent](<../03-develop-persist-start/expense-service/LAB 4 - QUARKUS PERSISTENT.md>).

**Reto adicional:** haz que crear un gasto con un `associateId` inexistente responda 400 en lugar de 500, y limita
`pageSize` a 100.
