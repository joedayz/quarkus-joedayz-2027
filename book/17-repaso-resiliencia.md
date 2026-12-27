# Capítulo 17. Repaso de resiliencia

> **Laboratorio:** [`17-tolerance-review-start`](../17-tolerance-review-start) ·
> **Solución:** [`17-tolerance-review-solution`](../17-tolerance-review-solution)

`session` muestra las sesiones de una conferencia y completa cada una con datos que pide a `speaker`. El objetivo es que
`session` **siga siendo útil aunque `speaker` esté caído o lento**.

## Qué debe ocurrir

| Endpoint | Si `speaker` falla | Política |
|---|---|---|
| `GET /sessions` | Devuelve las sesiones sin los datos completos | Fallback |
| `GET /sessions/{id}` | Igual, y deja de insistir | Circuit breaker y fallback |
| `GET /sessions/{id}/speakers` | Responde en 1 segundo como máximo | Timeout |
| `PUT /sessions/{id}/speakers/{name}` | Reintenta | Retry |

La clave del diseño es distinguir lo **esencial** de lo **accesorio**. Sin el título de la sesión no hay nada que
mostrar. Sin la biografía del ponente, la página sigue sirviendo.

## Romper a propósito

No sabrás si funciona hasta provocar el fallo. Este es el resultado de ejecutar la solución **sin** iniciar `speaker`:

| Petición | Código | Tiempo |
|---|---:|---:|
| `GET /sessions` | 200 | 0,6 s |
| `GET /sessions/{id}/speakers` | 200 | 1,0 s |
| `GET /sessions/{id}` | 200 | **10,0 s** |

Las dos primeras se comportan como esperábamos. La tercera responde bien, pero **tarda 10 segundos siempre**.

¿Por qué? El laboratorio simula lentitud en esa operación. El endpoint tiene circuit breaker y fallback, y ninguno actúa,
porque lento no es lo mismo que fallido: al final la llamada termina sin excepción. **Solo un timeout convierte la
lentitud en un fallo** que las demás políticas puedan atender.

Es la mejor razón para probar resiliencia con experimentos y no leyendo anotaciones. En el código, ese endpoint parecía
el mejor protegido.

### Experimentos que conviene hacer

1. Detén `speaker` y mide cada endpoint.
2. Vuelve a iniciarlo. ¿Cuánto tarda `session` en usarlo otra vez? Relaciónalo con el `delay` del circuit breaker.
3. Haz que `speaker` responda con lentitud en lugar de detenerlo.
4. Envía 50 peticiones simultáneas mientras está lento.

## Lista de verificación de la Parte V

- [ ] Mis imágenes no se ejecutan como root ni contienen secretos.
- [ ] Despliego con etiquetas de versión, nunca con `latest`.
- [ ] Toda llamada remota tiene un timeout.
- [ ] Solo reintento operaciones idempotentes, y en un único nivel.
- [ ] Mis fallbacks no inventan datos.
- [ ] Liveness no depende de nada externo.
- [ ] He detenido cada dependencia y sé qué ve el usuario.

## Laboratorio

Sigue la guía [LAB 20: Tolerance Review](../17-tolerance-review-start/LAB-20-GUIDE.md).

**Reto adicional:** agrega un `@Timeout` a `GET /sessions/{id}` y repite la medición. ¿Cuánto tarda ahora la primera
petición? ¿Y la cuarta?
