# Capítulo 16. Health checks

> **Laboratorio:** [`16-tolerance-health-start`](../16-tolerance-health-start) ·
> **Solución:** [`16-tolerance-health-solution`](../16-tolerance-health-solution)

**Al terminar este capítulo podrás:**

- distinguir liveness, readiness y startup;
- implementar comprobaciones propias;
- conectarlas con Kubernetes;
- evitar los errores que convierten un health check en la causa de una caída.

## Tres preguntas, tres consecuencias

Un proceso en ejecución no siempre está sano. La plataforma necesita preguntar, y cada pregunta provoca una reacción
distinta:

| Comprobación | Pregunta | Si falla, Kubernetes |
|---|---|---|
| **Liveness** | ¿Está irrecuperable? | **Reinicia** el contenedor |
| **Readiness** | ¿Puede atender ahora? | Deja de enviarle tráfico |
| **Startup** | ¿Terminó de arrancar? | Espera antes de hacer las otras dos |

La diferencia entre las dos primeras es la idea central del capítulo. *Reiniciar* sirve cuando el proceso está bloqueado
sin remedio. *Dejar de enviar tráfico* sirve cuando el problema pasará solo.

## Implementar comprobaciones

La extensión `quarkus-smallrye-health` publica:

| Ruta | Contenido |
|---|---|
| `/q/health/live` | Liveness |
| `/q/health/ready` | Readiness |
| `/q/health/started` | Startup |
| `/q/health` | Todas |

Responden 200 si todo está bien y 503 si algo falla. Para agregar una propia:

```java
@Liveness
@ApplicationScoped
public class LivenessHealthResource implements HealthCheck {

    @Inject
    StateService applicationState;

    @Override
    public HealthCheckResponse call() {
        return applicationState.isAlive()
                ? HealthCheckResponse.up("Liveness")
                : HealthCheckResponse.down("Liveness");
    }
}
```

Algunas extensiones agregan las suyas. Si usas un datasource, Quarkus incluye la conexión en readiness sin que escribas
nada:

```json
{
  "status": "UP",
  "checks": [
    { "name": "Service is ready", "status": "UP" },
    { "name": "Database connections health check", "status": "UP" }
  ]
}
```

### Lo que ocurre en el laboratorio

`quarkus-calculator` simula un arranque lento: las nueve primeras comprobaciones de readiness fallan.

```text
503 503 503 503 503 503 503 503 503 200 200
```

Después, al llamar a `/crash`, liveness pasa de 200 a 503. Con Kubernetes, el contenedor se reiniciaría solo.

## Conectar con Kubernetes

```yaml
startupProbe:
  httpGet:
    path: /q/health/started
    port: 8080
  periodSeconds: 2
  failureThreshold: 30
livenessProbe:
  httpGet:
    path: /q/health/live
    port: 8080
  periodSeconds: 10
  failureThreshold: 3
readinessProbe:
  httpGet:
    path: /q/health/ready
    port: 8080
  periodSeconds: 5
  timeoutSeconds: 2
```

- `periodSeconds`: cada cuánto pregunta.
- `failureThreshold`: cuántos fallos seguidos hacen falta para reaccionar.
- La sonda de inicio del ejemplo da hasta 60 segundos (2 × 30) para arrancar.

En **ECS** existe un solo *health check* de contenedor, más el del balanceador. Usa `/q/health/live` en el primero y
`/q/health/ready` en el segundo.

## Qué comprobar y dónde

Este es el error más caro: comprobar la base de datos en **liveness**.

1. La base de datos tiene un problema de 30 segundos.
2. Liveness falla en **todas** las réplicas.
3. Kubernetes las reinicia todas a la vez.
4. Al arrancar, todas abren conexiones al mismo tiempo sobre una base que se está recuperando.

Un problema breve en una dependencia se convierte en una caída completa.

| | Liveness | Readiness |
|---|---|---|
| Estado interno irrecuperable | Sí | |
| Base de datos propia | **Nunca** | Sí |
| Otro microservicio | **Nunca** | Con mucha prudencia |
| Cálculos costosos | No | No |

¿Por qué prudencia con otros servicios? Si A deja de estar listo porque B no lo está, y C porque A no lo está, un solo
fallo apaga toda la cadena. Si A puede ofrecer algo sin B, usa un fallback del capítulo 15 y sigue disponible.

**Criterio práctico:** si dudas, deja liveness lo más simple posible. Muchas aplicaciones no necesitan ninguna
comprobación propia ahí: si el proceso responde HTTP, está vivo.

### Apagado ordenado

Cuando Kubernetes retira un pod, conviene terminar lo que está en curso:

```properties
quarkus.shutdown.timeout=30s
```

La aplicación deja de aceptar peticiones nuevas y espera a las pendientes, como máximo ese tiempo.

## Seguridad

Los detalles de `/q/health` revelan qué tecnologías usas. No los publiques en internet. Quarkus permite moverlos a un
puerto interno de administración:

```properties
quarkus.management.enabled=true
```

Con esta opción, health y métricas pasan al puerto 9000. Recuerda actualizarlo en las sondas.

## Errores frecuentes

| Síntoma | Causa probable |
|---|---|
| Todos los pods se reinician a la vez | Una dependencia externa en liveness |
| El pod se reinicia siempre al arrancar | Falta la sonda de inicio o es muy corta |
| Errores durante cada despliegue | Falta readiness |
| El pod nunca recibe tráfico | Readiness no llega a estar bien; consulta `/q/health/ready` |
| Reinicios al azar con mucha carga | `timeoutSeconds` demasiado bajo |

## Resumen

- Liveness reinicia; readiness retira del tráfico.
- Las dependencias externas van en readiness, nunca en liveness.
- La sonda de inicio protege los arranques lentos.
- Un health check debe ser rápido y simple.

## Preguntas de repaso

1. La base de datos está caída. ¿Qué debería devolver cada comprobación?
2. ¿Qué pasaría sin sonda de inicio con una aplicación que tarda 60 segundos en arrancar?
3. ¿Por qué puede ser peligroso que readiness compruebe otros microservicios?
4. ¿Qué diferencia verá el usuario, durante un despliegue, si falta readiness?

## Laboratorio

Sigue la guía [LAB 19: Quarkus Health](../16-tolerance-health-start/LAB-19-QUARKUS-HEALTH.md).

**Reto adicional:** agrega una comprobación `@Startup` y explica en qué se diferencia de la de readiness que ya existe.
