# Apéndice B. Comandos esenciales

## Quarkus y Maven

| Comando | Para qué |
|--------------------------------------------|------------------------------------|
| `mvn quarkus:dev` | Modo de desarrollo |
| `mvn test` | Pruebas |
| `mvn verify -DskipITs=false` | Pruebas de integración con el artefacto |
| `mvn package` | Crear el artefacto |
| `mvn package -Dnative` | Crear el ejecutable nativo |
| `mvn quarkus:add-extension -Dextension=oidc` | Agregar una extensión |
| `mvn quarkus:list-extensions` | Ver las extensiones disponibles |
| `mvn dependency:tree` | Ver de dónde viene una dependencia |

En el modo dev: `r` ejecuta las pruebas, `s` reinicia, `d` abre la Dev UI y `q` termina.

## Contenedores

Con Docker, sustituye `podman` por `docker`.

| Comando | Para qué |
|--------------------------------------------|------------------------------------|
| `podman build -f src/main/docker/Dockerfile.jvm -t app .` | Construir la imagen |
| `podman run --rm -p 8080:8080 app` | Ejecutarla |
| `podman ps -a` | Ver los contenedores, también los detenidos |
| `podman logs -f NOMBRE` | Seguir su log |
| `podman exec -it NOMBRE sh` | Abrir una terminal dentro |
| `podman stats` | Ver el consumo de memoria y CPU |
| `podman system df` | Ver el espacio ocupado |

## Kubernetes

| Comando | Para qué |
|--------------------------------------------|------------------------------------|
| `kubectl apply -f k8s/` | Aplicar los manifiestos |
| `kubectl get pods -w` | Observar los pods |
| `kubectl describe pod NOMBRE` | Ver los eventos |
| `kubectl logs NOMBRE --previous` | Log del contenedor que falló |
| `kubectl rollout status deployment/NOMBRE` | Seguir una actualización |
| `kubectl rollout undo deployment/NOMBRE` | Volver a la versión anterior |
| `kubectl port-forward svc/NOMBRE 8080:8080` | Acceder desde tu equipo |

## Kafka

Dentro del contenedor, las herramientas están en `/opt/kafka/bin`.

| Comando | Para qué |
|--------------------------------------------|------------------------------------|
| `kafka-topics.sh --bootstrap-server localhost:9092 --list` | Ver los topics |
| `kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic T --from-beginning` | Leer los mensajes |
| `kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --all-groups` | Ver el retraso de cada grupo |

## Diagnóstico

| Comando | Para qué |
|--------------------------------------------|------------------------------------|
| `curl -i URL` | Ver el estado y las cabeceras |
| `curl -s URL/q/health` | Consultar la salud |
| `curl -s URL/q/metrics` | Consultar las métricas |
| `jcmd PID Thread.print` | Ver qué hace cada hilo |
| `jcmd PID GC.heap_info` | Ver el uso de memoria |
