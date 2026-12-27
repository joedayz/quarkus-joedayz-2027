# Capítulo 10. Repaso reactivo

> **Laboratorio:** [`10-reactive-review-start`](../10-reactive-review-start) ·
> **Solución:** [`10-reactive-review-solution`](../10-reactive-review-solution)

En este capítulo unes las tres piezas de la Parte III: un endpoint reactivo, una base de datos reactiva y Kafka.

## Qué vas a construir

`reactive-speaker` registra ponentes. Según su organización, avisa a un sistema distinto:

| Paso | Qué ocurre | Dónde |
|---|---|---|
| 1 | Llega `POST /speakers` | Endpoint |
| 2 | Se guarda el ponente | PostgreSQL |
| 3 | Se publica `SpeakerWasCreated` | Topic `speaker-was-created` |
| 4 | Se lee ese evento y se decide | Procesador |
| 5a | Si es empleado: `EmployeeSignedUp` | Topic `employees-signed-up` |
| 5b | Si es de la comunidad: `UpstreamMemberSignedUp` | Topic `upstream-members-signed-up` |

Antes de empezar, responde:

- ¿Qué recibe el cliente si Kafka está caído en el paso 3? ¿Y si falla el paso 4?
- ¿Qué clave pondrías a los mensajes?
- ¿Qué pasa si el paso 4 se ejecuta dos veces para el mismo ponente?

## Decisiones que vale la pena observar

### Un evento público y dos derivados

`SpeakerWasCreated` describe el hecho. Los otros dos son consecuencias que interesan a sistemas concretos. Mantener la
decisión en un procesador evita que el endpoint conozca a todos los interesados.

### El orden de las operaciones

```java
return Panache.<Speaker>withTransaction(newSpeaker::persist)
        .onItem().transform(inserted -> {
            emitter.send(new SpeakerWasCreated(inserted.id, ...));
            return Response.created(URI.create("/speakers/" + inserted.id)).build();
        });
```

El evento se envía **después** de confirmar la transacción. Así nunca se anuncia un ponente que no se guardó. Queda el
riesgo contrario, el de las dos escrituras del capítulo 09.

`emitter.send()` devuelve un `CompletionStage` que este código ignora, de modo que un fallo al publicar pasa
inadvertido. Puedes encadenarlo para responder con un error, a cambio de que crear un ponente dependa de Kafka. No hay
una respuesta única; lo importante es **decidirlo**.

### Esperar sin dormir

```java
await().until(eventsOut::sent, sent -> sent.size() == 1);
```

Awaitility comprueba la condición cada poco y termina en cuanto se cumple. Un `Thread.sleep(2000)` siempre tarda 2
segundos y, aun así, falla en una máquina lenta.

## Lista de verificación de la Parte III

- [ ] Puedo explicar por qué un servicio bloqueante se satura con la CPU libre.
- [ ] Sé en qué hilo se ejecuta un método según lo que devuelve.
- [ ] Reconozco un `Uni` al que nadie se suscribe.
- [ ] Distingo `map` de `flatMap`.
- [ ] Sé qué garantiza Kafka sobre el orden y la repetición.
- [ ] Mis consumidores toleran mensajes duplicados.
- [ ] Puedo justificar por qué un caso necesita eventos y no una llamada REST.

## Laboratorio

Sigue la guía
[LAB 13: Reactive Review](../10-reactive-review-start/reactive-speaker/LAB-13-GUIDE.md).

**Reto adicional:** configura una `dead-letter-queue`, publica un mensaje con JSON inválido y comprueba que los
siguientes se procesan.
