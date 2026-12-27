# Capítulo 09. Arquitectura dirigida por eventos con Kafka

> **Laboratorio:** [`09-reactive-eda-start`](../09-reactive-eda-start) ·
> **Solución:** [`09-reactive-eda-solution`](../09-reactive-eda-solution)

**Al terminar este capítulo podrás:**

- decidir cuándo usar eventos y cuándo una llamada directa;
- explicar topics, particiones, offsets y grupos de consumidores;
- producir y consumir eventos con Quarkus;
- diseñar consumidores que toleren mensajes repetidos y fallos;
- describir los patrones Outbox, Saga y CQRS.

## Dejar de esperar

En el laboratorio, un banco crea cuentas. Al crear una, hay que clasificarla y analizar si presenta riesgo de fraude.
Con llamadas directas, `joedayz-bank` tendría que llamar a `fraud-detector` y esperar:

- si el detector está caído, no se pueden crear cuentas;
- si es lento, crear una cuenta es lento;
- si mañana otro equipo quiere enterarse, hay que cambiar el banco.

Con eventos, el banco **anuncia lo que ocurrió** y sigue con su trabajo. Quien esté interesado reacciona a su ritmo.

| | Comando | Evento |
|---|---|---|
| Expresa | Una orden: `CreateAccount` | Un hecho pasado: `BankAccountWasCreated` |
| Destinatario | Uno conocido | Cualquiera, o nadie |
| Puede rechazarse | Sí | No: ya ocurrió |

Por eso los eventos se nombran en pasado.

El costo es la **consistencia eventual**. Durante un instante, la cuenta existe sin clasificar. Si el negocio no puede
aceptarlo, una llamada directa es la mejor opción.

## Kafka en cinco conceptos

- **Topic:** el canal donde se publican eventos de un tipo, como `bank-account-was-created`.
- **Partición:** cada topic se divide en partes. El orden se garantiza **solo dentro de una partición**.
- **Offset:** la posición de un mensaje en su partición.
- **Clave:** los mensajes con la misma clave van a la misma partición. Usa el id de la cuenta para que sus eventos
  conserven el orden.
- **Grupo de consumidores:** las instancias que se reparten el trabajo.

A diferencia de una cola clásica, leer un mensaje no lo borra. Kafka lo conserva durante el tiempo configurado, y cada
grupo recuerda hasta dónde leyó.

### Grupos: repartir o difundir

Tras crear tres cuentas en el laboratorio, Kafka muestra esto:

```text
GROUP            TOPIC                      PARTITION  CURRENT-OFFSET  LOG-END-OFFSET  LAG
fraud-detector   bank-account-was-created   0          3               3               0
joedayz-bank     bank-account-was-created   0          3               3               0
```

Son dos grupos y **cada uno recibió los tres eventos**. Dentro de un grupo, en cambio, cada mensaje llega a una sola
instancia. Quarkus usa el nombre de la aplicación como nombre de grupo.

La columna `LAG` indica cuántos mensajes faltan por procesar. Es la métrica más importante de un consumidor: si crece
sin parar, no da abasto. Para repartir más hacen falta más particiones, porque **las instancias que excedan el número
de particiones quedan sin trabajo**.

## Producir y consumir

Quarkus conecta el código con Kafka por medio de **canales**. El código habla de canales; la configuración los asocia a
topics.

```java
@Channel("new-bank-accounts-out")
Emitter<BankAccountWasCreated> emitter;

emitter.send(new BankAccountWasCreated(id, balance));
```

```java
@Incoming("new-bank-accounts-in")
public CompletionStage<Void> sendEventNotifications(Message<BankAccountWasCreated> message) {
    BankAccountWasCreated event = message.getPayload();
    ...
    return message.ack();
}
```

```properties
mp.messaging.outgoing.new-bank-accounts-out.connector=smallrye-kafka
mp.messaging.outgoing.new-bank-accounts-out.topic=bank-account-was-created

mp.messaging.incoming.new-bank-accounts-in.connector=smallrye-kafka
mp.messaging.incoming.new-bank-accounts-in.topic=bank-account-was-created
mp.messaging.incoming.new-bank-accounts-in.auto.offset.reset=earliest
```

`auto.offset.reset` solo se aplica la primera vez que un grupo se conecta: `earliest` lee desde el principio y
`latest`, solo lo nuevo.

Si no necesitas controlar la confirmación, recibe directamente el evento. Quarkus confirma cuando el método termina
bien:

```java
@Incoming("new-bank-accounts-in")
public void process(BankAccountWasCreated event) { ... }
```

### El evento es un contrato

Los consumidores dependen de su formato, y no siempre sabes quiénes son. Agregar campos opcionales es seguro. Quitar o
renombrar uno los rompe. Observa también que cada servicio tiene **su propia clase** `BankAccountWasCreated`: comparten
el formato, no el código. En sistemas grandes, un *schema registry* verifica la compatibilidad de forma automática.

## Los mensajes pueden repetirse

Kafka entrega, por defecto, **al menos una vez**. Si el consumidor procesa un mensaje y cae antes de confirmarlo, lo
recibirá de nuevo.

La defensa es la **idempotencia**: procesar dos veces debe dar el mismo resultado que una.

| Operación | ¿Idempotente? |
|---|---|
| `type = 'premium'` | Sí |
| `balance = balance + 100` | No |
| Enviar un correo | No |

Cuando la operación no lo es por naturaleza, guarda el identificador del evento en la misma transacción y descarta los
que ya procesaste.

### Cuando el procesamiento falla

```properties
mp.messaging.incoming.new-bank-accounts-in.failure-strategy=dead-letter-queue
```

| Estrategia | Qué hace | Cuándo |
|---|---|---|
| `fail` | Detiene el consumidor (por defecto) | El orden es crítico |
| `ignore` | Registra el error y continúa | Perder mensajes es aceptable |
| `dead-letter-queue` | Aparta el mensaje en otro topic y continúa | Lo más habitual |

Distingue dos tipos de fallo. Uno **temporal**, como una base caída, merece reintentos. Un mensaje **inválido** fallará
siempre, y reintentarlo bloquea a los que vienen detrás.

## El problema de las dos escrituras

Mira con atención lo que hace el banco:

1. guarda la cuenta en la base de datos;
2. envía el evento a Kafka.

Si el servicio cae entre ambos pasos, la cuenta existe y nadie se entera. Invertir el orden solo cambia el problema. Y
`@Transactional` no ayuda, porque Kafka no participa en la transacción de la base de datos.

La solución habitual es el patrón **Outbox**: en la misma transacción se guardan la cuenta y una fila en la tabla
`outbox`. Otro proceso lee esa tabla y publica en Kafka. **Debezium** hace esa lectura a partir del registro de cambios
de la base, y Quarkus tiene una extensión para ello.

## Saga y CQRS

**Saga.** Cuando una operación abarca varios servicios no hay una transacción global. Una saga la divide en pasos
locales, y si uno falla ejecuta **compensaciones**: cancelar la reserva, devolver el dinero.

| | Coreografía | Orquestación |
|---|---|---|
| Quién decide | Cada servicio reacciona a eventos | Un coordinador |
| Ventaja | Sin punto central | El flujo se lee en un solo lugar |
| Conviene con | 2 o 3 pasos | Flujos largos |

**CQRS** separa el modelo que escribe del que lee. Los eventos mantienen al día una vista preparada para consultas.
Resulta útil cuando las lecturas son muchas o muy distintas de las escrituras. Añade complejidad, así que no lo adoptes
por defecto.

## Probar sin Kafka

El conector `smallrye-testing` reemplaza a Kafka por canales en memoria:

```java
@Inject
@Connector("smallrye-testing")
TestingConnector connector;

@Test
void testNotificationForHighRiskAlerts() {
    TestIncoming<BankAccountWasCreated> in = connector.incoming("new-bank-accounts-in");
    TestOutgoing<HighRiskAccountWasDetected> out = connector.outgoing("high-risk-alerts-out");

    in.deliver(new BankAccountWasCreated(200L, 200000L));

    assertEquals(1, out.sent().size());
}
```

Es rápido y perfecto para probar la lógica. No verifica la serialización ni la configuración de los topics; para eso,
deja que Dev Services inicie un Kafka real. Si el procesamiento es asíncrono, espera el resultado con Awaitility en
lugar de usar `Thread.sleep`.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| El consumidor no recibe nada | Falta `auto.offset.reset=earliest` y los mensajes son anteriores |
| Dos servicios se reparten los mensajes | Comparten nombre de grupo |
| Agregar instancias no acelera | Hay menos particiones que instancias |
| Un mensaje detiene todo | Estrategia `fail` con un mensaje inválido |
| Funciona en local y no en el contenedor | Kafka anuncia `localhost` como dirección |

## Resumen

- Un evento cuenta lo que pasó; quien lo publica no sabe quién lo usa.
- El orden existe por partición, y la clave decide la partición.
- Diseña para recibir mensajes repetidos.
- Guardar y publicar no es atómico: considera Outbox.
- Las sagas compensan; no revierten.

## Preguntas de repaso

1. ¿Por qué `BankAccountWasCreated` es mejor nombre que `CreateBankAccount` para un evento?
2. Un topic tiene 3 particiones y despliegas 5 instancias del consumidor. ¿Qué ocurre?
3. Un consumidor suma puntos a un cliente por cada compra. ¿Qué riesgo hay y cómo lo evitas?
4. El servicio guarda en la base y cae antes de publicar. ¿Qué patrón lo resuelve?

## Laboratorio

Sigue la guía
[LAB 12: Reactive Messaging](../09-reactive-eda-start/LAB-12-QUARKUS-REACTIVE-MESSAGING.md).

**Reto adicional:** detén `fraud-detector`, crea dos cuentas y vuelve a iniciarlo. ¿Se analizan? Explica el resultado
con los conceptos de offset y grupo.
