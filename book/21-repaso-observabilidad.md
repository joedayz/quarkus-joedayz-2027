# Capítulo 21. Repaso de observabilidad

> **Laboratorio:** [`21-monitor-review-start`](../21-monitor-review-start) ·
> **Solución:** [`21-monitor-review-solution`](../21-monitor-review-solution)

El dashboard de la conferencia va lento y nadie sabe por qué. Tu trabajo es encontrar la causa **con datos** y demostrar
que la corregiste.

## El método

1. **Confirmar.** ¿Cuánto tarda? ¿Siempre? ¿Para todos?
2. **Localizar.** ¿Qué servicio? ¿Qué operación?
3. **Explicar.** ¿Por qué?
4. **Corregir** una sola cosa.
5. **Medir de nuevo.** Si no mejora, deshaz el cambio.

El error habitual es saltar del paso 1 al 4. Alguien sospecha de la base de datos, agrega una caché y ahora hay dos
problemas.

## Aplicarlo al laboratorio

### Localizar con trazas

`sessions` llama a `speakers`. La traza muestra que casi todo el tiempo se va en la segunda, pero no en qué parte. La
instrumentación automática llega hasta el endpoint.

### Explicar con un span propio

```java
@WithSpan
public List<Speaker> all() {
    Log.info("Retrieving all speakers from database");
    ...
    return Speaker.listAll();
}
```

Ahora la traza incluye el método, y dentro de él aparece un hueco de 5 segundos: una operación redundante que se ejecuta
antes de la consulta. Cada nivel de detalle reduce el lugar donde buscar.

### Vigilar con una métrica

```java
@Counted("callsToGetSessions")
```

La traza explica **una** petición. La métrica dirá si el problema vuelve mañana.

### Registrar con contexto

```properties
%dev.quarkus.log.console.json.enabled=false
%dev.quarkus.log.console.format=%d %-5p %m - traceId=%X{traceId}, spanId=%X{spanId}%n
```

Texto en desarrollo y JSON en producción, siempre con `traceId`.

## Un ejercicio de guardia

Son las 3 de la mañana y suena una alerta: *el 8 % de las peticiones a `/sessions` falla*. Ordena estas acciones:

- Buscar en los logs el `traceId` de una petición fallida.
- Comprobar en Grafana desde cuándo ocurre y si coincide con un despliegue.
- Abrir la traza y ver en qué servicio aparece el error.
- Volver a la versión anterior.

Un orden razonable: primero el panel; si coincide con un despliegue, **vuelve atrás de inmediato** y sigue investigando
con el servicio ya recuperado. Durante un incidente, restablecer el servicio va antes que entender la causa.

## Lista de verificación de la Parte VI

- [ ] Mis logs de producción son JSON e incluyen `traceId`.
- [ ] No registro datos personales ni secretos.
- [ ] Tengo métricas de peticiones, errores y duración de cada servicio.
- [ ] Ninguna etiqueta tiene valores ilimitados.
- [ ] Comprobé que las trazas **llegan** a su destino.
- [ ] Cada alerta exige una acción concreta.
- [ ] Puedo pasar de una métrica a una traza y de ella a un log.

## Laboratorio

Sigue la guía [LAB 24: Monitor Review](../21-monitor-review-start/LAB-24-GUIA.md).

**Reto adicional:** pide a un compañero que introduzca un problema de rendimiento sin decirte dónde. Encuéntralo sin leer
el código.
