# Capítulo 14. Despliegue en contenedores y Kubernetes

> **Laboratorio:** [`14-deploy-k8s-start`](../14-deploy-k8s-start)

**Al terminar este capítulo podrás:**

- construir imágenes pequeñas y seguras;
- describir los objetos básicos de Kubernetes y cómo se relacionan;
- desplegar dos servicios que se comunican;
- elegir entre ECS y EKS en AWS;
- explicar qué aporta un API Gateway.

## La imagen

Una imagen contiene la aplicación y todo lo que necesita. El `Dockerfile.jvm` de Quarkus copia por capas, de lo que
cambia menos a lo que cambia más:

```dockerfile
FROM registry.access.redhat.com/ubi10/openjdk-25:1.24
COPY --chown=185 target/quarkus-app/lib/ /deployments/lib/
COPY --chown=185 target/quarkus-app/*.jar /deployments/
COPY --chown=185 target/quarkus-app/app/ /deployments/app/
COPY --chown=185 target/quarkus-app/quarkus/ /deployments/quarkus/
USER 185
```

Si solo cambias tu código, se reconstruye la capa `app/`, de unos pocos kilobytes. Las bibliotecas quedan en caché.

Buenas prácticas:

- **No ejecutes como root.** La línea `USER 185` lo evita.
- **Etiqueta con una versión**, no con `latest`. Con `latest` no sabes qué hay desplegado ni puedes volver atrás.
- **No incluyas secretos.** Aunque los borres en una capa posterior, siguen en la anterior.
- **Analiza vulnerabilidades** en el pipeline y reconstruye con frecuencia para recibir parches de la imagen base.

### La memoria en contenedores

La JVM detecta el límite del contenedor. La imagen de Red Hat reserva para el *heap* el 80 % de ese límite. El resto lo
usan los hilos, las clases y los buffers. Si el proceso supera el límite, el sistema lo termina y verás `OOMKilled`, con
código 137.

## Qué hace Kubernetes

Le describes el **estado deseado** («quiero tres copias de este servicio») y él trabaja sin parar para mantenerlo. Si una
copia cae, crea otra.

| Objeto | Para qué |
|---|---|
| Pod | Uno o más contenedores que viven juntos. Es desechable |
| Deployment | Mantiene un número de pods y gestiona las actualizaciones |
| Service | Un nombre y una dirección estables para un grupo de pods |
| ConfigMap | Configuración |
| Secret | Datos sensibles |
| Ingress o Gateway | Entrada desde el exterior |

### Un Deployment

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: expense-service
spec:
  replicas: 2
  selector:
    matchLabels:
      app: expense-service
  template:
    metadata:
      labels:
        app: expense-service
    spec:
      containers:
      - name: expense-service
        image: joedayz/expense-service:1.0.0
        ports:
        - containerPort: 8080
        resources:
          requests:
            cpu: 100m
            memory: 256Mi
          limits:
            memory: 512Mi
```

Las **etiquetas** unen las piezas: el Deployment y el Service encuentran sus pods por `app: expense-service`. Si no
coinciden, el Service existe y no lleva a ninguna parte.

`requests` es lo que se reserva y decide en qué nodo cabe el pod. `limits` es el máximo.

### Dos servicios que se comunican

```yaml
kind: ConfigMap
metadata:
  name: expense-client-config
data:
  EXPENSE_SVC: http://expense-service:8080
```

`expense-service` es el nombre del Service. Kubernetes lo resuelve por DNS y reparte las peticiones entre los pods. Es la
misma idea del capítulo 04B: la aplicación usa un nombre, y el entorno decide a dónde apunta.

### Configuración y secretos

El ConfigMap y el Secret llegan al contenedor como variables de entorno, y Quarkus los lee como viste en el capítulo 01.
La misma imagen sirve en todos los entornos.

Un Secret está codificado en Base64, **no cifrado**. Limita quién puede leerlos, activa el cifrado en el clúster y no los
guardes en git. En AWS lo habitual es mantenerlos en Secrets Manager y sincronizarlos.

### Actualizar sin cortes

En una actualización gradual, Kubernetes crea un pod nuevo, espera a que esté listo y retira uno antiguo. ¿Cómo sabe que
está listo? Por los *health checks* del capítulo 16. Sin ellos, enviará tráfico a pods que todavía no pueden atender.

```bash
kubectl rollout status deployment/expense-service
kubectl rollout undo deployment/expense-service
```

## Desplegar en tu equipo

La carpeta del laboratorio incluye variantes para Podman y Docker Desktop. Los comandos que más usarás:

| Comando | Para qué |
|---|---|
| `kubectl apply -f k8s/` | Aplicar los manifiestos |
| `kubectl get pods` | Ver el estado |
| `kubectl describe pod NOMBRE` | Ver los eventos: el primer lugar donde mirar |
| `kubectl logs NOMBRE --previous` | Ver el log del contenedor que falló |
| `kubectl port-forward svc/NOMBRE 8080:8080` | Probar sin exponer el servicio |

## AWS: ECS o EKS

| | ECS con Fargate | EKS |
|---|---|---|
| Qué es | El orquestador propio de AWS | Kubernetes administrado |
| Curva de aprendizaje | Suave | Pronunciada |
| Portabilidad | Solo AWS | Cualquier Kubernetes |
| Herramientas | Las de AWS | Todo el ecosistema de Kubernetes |
| Conviene | Equipos pequeños que ya usan AWS | Equipos con experiencia o varias nubes |

Los conceptos se corresponden: una *task definition* equivale a la plantilla del pod, y un *service* de ECS, al
Deployment junto con el Service.

En ambos casos necesitas ECR para las imágenes, un balanceador para la entrada, un rol de IAM con los permisos mínimos y
CloudWatch para los logs. El capítulo 22 automatiza el despliegue en ECS.

> Los recursos en la nube generan costos aunque no los uses. Elimínalos al terminar cada laboratorio.

## Otras nubes

La carpeta incluye guías para **Azure** (AKS) y **Google Cloud** (GKE y Cloud Run). Los manifiestos de Kubernetes son casi
idénticos. Cambian el registro de imágenes, la autenticación y el balanceador.

Cloud Run ejecuta contenedores sin administrar un clúster y puede escalar a cero, un caso donde el ejecutable nativo del
capítulo 04 encaja muy bien.

## API Gateway

Con veinte servicios, no conviene que los clientes conozcan veinte direcciones. Un **API Gateway** es la entrada única.
Se ocupa de lo que es común a todos:

- enrutar cada petición a su servicio;
- terminar TLS;
- rechazar tokens inválidos;
- limitar el número de peticiones por cliente.

Mantén fuera de él la lógica de negocio: si se la pones, tendrás un monolito en la puerta. Y no elimines las
comprobaciones de cada servicio, porque alguien puede llegar por dentro.

## Errores frecuentes

| Estado o síntoma | Causa probable |
|---|---|
| `ImagePullBackOff` | Nombre incorrecto o sin permiso para el registro |
| `CrashLoopBackOff` | La aplicación termina al arrancar; mira `logs --previous` |
| `OOMKilled` | Superó el límite de memoria |
| `Pending` | Ningún nodo tiene los recursos pedidos |
| El Service no responde | Las etiquetas del selector no coinciden |
| `exec format error` | Imagen de ARM en un nodo x86, o al revés |

El último aparece a menudo si compilas en un Mac con Apple Silicon. Construye con `--platform linux/amd64`.

## Resumen

- Una imagen por versión, sin root y sin secretos.
- Describes el estado deseado; Kubernetes lo mantiene.
- Las etiquetas conectan Deployment, Service y pods.
- La configuración cambia por entorno; la imagen, no.
- ECS es más simple; EKS, más portable.

## Preguntas de repaso

1. ¿Por qué copiar las bibliotecas antes que tu código acelera las construcciones?
2. ¿Qué diferencia hay entre un Deployment y un Service?
3. Un pod está en `CrashLoopBackOff`. ¿Qué dos comandos ejecutas primero?
4. ¿Es seguro guardar un Secret de Kubernetes en git, si ya está en Base64?

## Laboratorio

Elige un entorno y sigue su guía:

- [Podman](../14-deploy-k8s-start/podman/README.md) o
  [Docker Desktop](../14-deploy-k8s-start/docker-desktop/README.md)
- [Amazon ECS](../14-deploy-k8s-start/ecs/README.md) o [Amazon EKS](../14-deploy-k8s-start/eks/README.md)
- [Azure](../14-deploy-k8s-start/azure/README.md) o [Google Cloud](../14-deploy-k8s-start/gcp/README.md)

**Reto adicional:** elimina un pod con `kubectl delete pod` mientras envías peticiones. ¿Se pierde alguna con una réplica?
¿Y con dos?
