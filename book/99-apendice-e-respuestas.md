# Apéndice E. Respuestas a las preguntas de repaso

## Capítulo 01

1. **700.** La variable de entorno (ordinal 300) tiene prioridad sobre `application.properties` (ordinal 250),
   aunque el valor del archivo use el perfil activo.
2. `PAYMENT_API_TIME_OUT`.
3. Oculta que falta la configuración. La aplicación intenta conectarse al lugar equivocado y el error aparece
   más tarde y con un mensaje menos claro.
4. Quarkus conserva `postgresql` y muestra una advertencia, porque `db-kind` es una propiedad de build. Hay que
   recompilar.
5. La aplicación no arranca y el error `SRCFG00050` señala la propiedad desconocida.
