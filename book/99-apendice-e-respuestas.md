# Apéndice E. Respuestas a las preguntas de repaso

## Capítulo 00

1. *Independiente* significa que puede desplegarse sin coordinar con otros. Importa más que el tamaño: un servicio
   pequeño que obliga a desplegar otros tres no aporta las ventajas de los microservicios.
2. Buscar clases y anotaciones, resolver la inyección y procesar parte de la configuración. Además de la velocidad,
   muchos errores aparecen al compilar.
3. Porque la plataforma (BOM) fija un conjunto de versiones probadas juntas.
4. Hay una sola instancia compartida por todas las peticiones, así que un usuario podría ver los datos de otro.

## Capítulo 01

1. **700.** La variable de entorno (ordinal 300) tiene prioridad sobre `application.properties` (ordinal 250),
   aunque el valor del archivo use el perfil activo.
2. `PAYMENT_API_TIME_OUT`.
3. Oculta que falta la configuración. La aplicación intenta conectarse al lugar equivocado y el error aparece
   más tarde y con un mensaje menos claro.
4. Quarkus conserva `postgresql` y muestra una advertencia, porque `db-kind` es una propiedad de build. Hay que
   recompilar.
5. La aplicación no arranca y el error `SRCFG00050` señala la propiedad desconocida.

## Capítulo 02

1. `POST` no es idempotente: el pago pudo procesarse y repetirlo cobraría dos veces. Una solución es enviar un
   identificador único de la operación, para que el servidor detecte repeticiones.
2. 400 si falta un campo, porque el cliente debe corregirlo. Si la base no responde, 500 o 503, porque el fallo es del
   servidor y puede ser temporal.
3. Ata la API al modelo interno: cualquier cambio puede romper a los clientes o exponer datos por accidente.
4. La URL configurada. Si es `localhost`, apunta al propio contenedor.

## Capítulo 03

1. Sí, si la entidad se cargó en esa transacción. Hibernate detecta el cambio y genera el `UPDATE`.
2. Es el problema N+1: una consulta para la lista y otra por cada asociado. Se corrige cargando la relación en la
   misma consulta, por ejemplo con `join fetch`.
3. Retiene una conexión mientras espera, y un *rollback* no deshace el pago ya realizado.
4. Como máximo 12 (100 / 8 = 12,5), y mejor algo menos para dejar conexiones a tareas administrativas y a los
   despliegues, cuando conviven réplicas nuevas y antiguas.

## Capítulo 04

1. El compilador JIT optimiza con datos reales de uso, que la compilación anticipada no tiene.
2. Suponer que todo el código alcanzable se conoce al compilar. La reflexión es la técnica que más lo complica.
3. No. La compilación en contenedor produce un ejecutable de Linux; hay que ejecutarlo en una imagen.
4. Guarda los datos en memoria: se pierden al eliminar la instancia y no se comparten entre instancias.

## Capítulo 05

1. H2 y PostgreSQL difieren en tipos, funciones y bloqueos. La prueba verifica un comportamiento distinto al real.
2. `@InjectMock` reemplaza el bean por uno sin comportamiento; `@InjectSpy` conserva el real y registra las llamadas.
3. La aplicación corre en otro proceso, y la prueba no puede acceder a sus beans.
4. Fallará con cualquier refactorización, aunque el resultado siga siendo correcto.

## Capítulo 07

1. 200 peticiones por segundo como máximo: 200 hilos entre 1 segundo por petición.
2. Un `Uni` es una receta. Sin una suscripción, no se ejecuta.
3. Bloquea el event loop y detiene a todas las peticiones que ese hilo atiende. Necesita `@Blocking`.
4. La programación reactiva es una técnica dentro de un servicio. Un sistema reactivo es un diseño entre servicios basado
   en mensajes.

## Capítulo 08

1. Muy poco: la consulta sigue bloqueando un hilo, y además puede bloquear el event loop.
2. Un hilo atiende muchas peticiones a la vez, y una petición puede continuar en distintos momentos.
3. `map` produce un `Uni` dentro de otro, y el interior no se suscribe. Hay que usar `flatMap`.
4. Cuando los elementos llegan poco a poco o son demasiados para tenerlos juntos en memoria.

## Capítulo 09

1. Un evento describe un hecho pasado. El otro nombre expresa una orden, que es un comando.
2. Tres instancias trabajan y dos quedan sin particiones asignadas.
3. Sumar dos veces si el mensaje se repite. Se evita guardando el id del evento en la misma transacción y descartando los
   ya procesados.
4. Outbox.

## Capítulo 11

1. Puede verlos, porque el contenido no está cifrado. No puede cambiarlos sin invalidar la firma.
2. 401 para el caducado y 403 para el que no tiene el rol.
3. Cualquier usuario puede escribir el nombre de otro. La identidad debe salir del token.
4. El token seguirá siendo válido hasta que caduque. Por eso conviene que duren minutos.

## Capítulo 12

1. Client Credentials para el proceso nocturno. Authorization Code con PKCE para la aplicación web.
2. Está destinado a la aplicación cliente, para saber quién es el usuario. A los servicios se les envía el *access token*.
3. Nada visible: obtiene las claves nuevas de la dirección que publica Keycloak.
4. Alguien podría suplantar al servidor de identidad y emitir tokens válidos para tu servicio. Además, lo provisional
   suele quedarse.

## Capítulo 14

1. Las bibliotecas cambian poco. Su capa se reutiliza y solo se reconstruye la de tu código.
2. El Deployment mantiene los pods en marcha; el Service les da un nombre y una dirección estables.
3. `kubectl describe pod` y `kubectl logs --previous`.
4. No. Base64 es una codificación, y cualquiera puede revertirla.

## Capítulo 15

1. Los clientes esperan y acumulan recursos ocupados, hasta que ellos también dejan de responder.
2. Nueve: 3 intentos de A por 3 intentos de B.
3. Circuit breaker, para no insistir, y un fallback que muestre la página sin recomendaciones.
4. No directamente, porque pudo haberse cobrado. Primero consulta su estado, o usa un identificador único de operación.

## Capítulo 16

1. Liveness, UP. Readiness, DOWN.
2. Liveness empezaría a fallar antes de que termine de arrancar y el contenedor se reiniciaría en bucle.
3. Un solo fallo puede retirar del tráfico a toda la cadena de servicios.
4. Errores o conexiones rechazadas, porque llegan peticiones a pods que aún no pueden atenderlas.

## Capítulo 18

1. `INFO` o `DEBUG` para la contraseña errónea, aunque conviene contarla en una métrica. `ERROR` para la base de datos.
2. El disco se pierde con el contenedor, y nadie recoge ese archivo.
3. Permite reunir los mensajes de todos los servicios sobre una misma petición.
4. Escribe la contraseña en el log.

## Capítulo 19

1. Gauge para las conexiones; contador para los pagos rechazados.
2. Una serie por usuario, lo que agota la memoria de Prometheus.
3. Los percentiles, como p95 y p99.
4. Describe una causa posible, no un efecto en el usuario. La CPU puede estar alta y el servicio, bien.

## Capítulo 20

1. No en el trabajo propio de ese span, que solo ocupa 20 ms, sino en sus hijos.
2. Cada servicio decide por su cuenta, y unos guardan su parte y otros no.
3. Que el puerto y el protocolo OTLP coincidan.
4. Un span es un registro individual. En una métrica, cada valor distinto crea una serie nueva.

## Capítulo 23

1. No. Mejoran la capacidad de atender peticiones simultáneas, no la duración de cada una.
2. Los virtual threads son baratos y no conviene reutilizarlos. Lo que se quiere limitar es el acceso al recurso.
3. No. Es trabajo de CPU, sin esperas que aprovechar.
4. Al proveedor de precios, que nunca recibía más de 10 llamadas simultáneas.

## Capítulo 24

1. No necesariamente. El modelo genera lo más probable, no lo verificado. Hay que darle la fuente y una salida ante la
   duda.
2. Porque cada llamada es independiente y nadie reenvía los mensajes anteriores.
3. No cabrían en el contexto, y se pagarían en cada pregunta. Hay que buscar primero los relevantes.
4. Un error parecería una respuesta válida, y podría revelar detalles internos.

## Capítulo 25

1. Para distinguir los fallos que ya existían de los que causa la migración.
2. La versión de Java, los Dockerfile, las imágenes de base de datos, las propiedades con prefijo de perfil y la
   documentación.
3. Por ejemplo: leer los avisos del arranque, llamar a cada endpoint y confirmar que llegan las trazas y las métricas.
4. El error de compilación se ve de inmediato. La propiedad ignorada cambia el comportamiento sin que nadie lo note.

## Capítulo 26

1. Tu aplicación. El modelo solo pide que se ejecute, con unos argumentos.
2. Porque en cada mensaje se reenvían los anteriores, y se pagan como entrada.
3. Por el log de la petición. Si el dato viaja en ella, revisa si el prompt impide usarlo.
4. Que el modelo real responda bien, o que decida usar la herramienta.

## Capítulo 27

1. No. Es un dato exacto y cambiante: conviene una herramienta que consulte la base de datos.
2. Los fragmentos recuperados. Si el correcto no está, el problema no es el prompt.
3. Cada modelo representa el significado a su manera, y sus vectores no son comparables.
4. Porque hay preguntas sin respuesta que puntúan más que otras que sí la tienen.
5. Al buscar, con un filtro según el usuario, antes de que el texto llegue al modelo.

## Capítulo 28

1. Flujo. Los pasos se conocen de antemano y no hay nada que decidir.
2. Porque solo publica funciones Java. El modelo lo usa el cliente.
3. Porque un prompt puede ignorarse o manipularse. Sin la herramienta, la acción es imposible.
4. Recibes sus descripciones y resultados en tu modelo, y tus datos pueden acabar en él.

## Capítulo 29

1. No. Siempre hay otra forma de escribirlas. Lo importante es limitar lo que podrían conseguir.
2. Repetirla y leer los fallos. La variación es normal; si persiste, comprueba si cambió el modelo.
3. Porque el proveedor funciona. Si contara, un usuario podría abrir el circuito para todos.
4. Por ejemplo: el falso positivo del guardrail de salida y el error propio que ocultaba el *fallback*.
