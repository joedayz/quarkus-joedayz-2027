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
