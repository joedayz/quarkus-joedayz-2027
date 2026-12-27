# Microservicios cloud-native con Quarkus 4, Java 25 e IA

Índice del libro del curso. Cada capítulo lleva el **mismo número que su sesión** en el repositorio.

**Tipos de capítulo**

- **Teoría**: desarrolla los conceptos de la sesión y termina en su laboratorio.
- **Práctica**: capítulo breve que integra lo aprendido en la parte (sesiones `*-review`).
- **Nuevo**: el laboratorio todavía no existe en el repositorio.

**Estructura de cada capítulo**: objetivos, problema que resuelve, lecciones, errores frecuentes, resumen,
preguntas de repaso y enlace al laboratorio (`start` y `solution`).

**Capítulos escritos**: 00 a 23, 25 y 30. Pendientes: 24 y 26 a 29, dedicados a la IA.

## Vista general

| Parte | Capítulos | Tema |
|---|---|---|
| I | 00 a 04B | Fundamentos y desarrollo con Quarkus |
| II | 05 y 06 | Testing |
| III | 07 a 10 | Programación reactiva y eventos |
| IV | 11 a 13 | Seguridad |
| V | 14 a 17 | Despliegue y resiliencia |
| VI | 18 a 21 | Observabilidad |
| VII | 22 y 23 | Proyecto integrador y concurrencia moderna |
| VIII | 24 a 29 | Quarkus 4 e inteligencia artificial |
| IX | 30 | Proyecto final |

---

## Parte I. Fundamentos y desarrollo con Quarkus

### Capítulo 00. Introducción a Quarkus y al entorno de trabajo
*Teoría. Sesión: `00-start-setup`*

- 00.1 Del monolito a los microservicios: qué se gana y qué se paga
- 00.2 Qué es Quarkus: trabajo en build time frente a runtime
- 00.3 El ecosistema: extensiones, plataforma (BOM), MicroProfile y Jakarta EE
- 00.4 Preparar el entorno: Java 25, Maven y contenedores
- 00.5 Primer proyecto: estructura, modo dev, live reload y Dev UI

### Capítulo 01. Configuración con MicroProfile Config
*Teoría. Sesión: `01-develop-config`*

- 01.1 Por qué externalizar la configuración
- 01.2 Fuentes de configuración y orden de precedencia
- 01.3 Inyectar valores con `@ConfigProperty`
- 01.4 Agrupar propiedades con `@ConfigMapping`
- 01.5 Expresiones, valores por defecto y `Optional`
- 01.6 Perfiles `dev`, `test` y `prod`
- 01.7 Variables de entorno, archivo `.env` y manejo de secretos

### Capítulo 02. Servicios REST
*Teoría. Sesión: `02-develop-rest`*

- 02.1 Principios REST: recursos, verbos y códigos de estado
- 02.2 Endpoints con Quarkus REST
- 02.3 Serialización JSON y cambios de Jackson 3
- 02.4 Documentar la API con OpenAPI y Swagger UI; enfoque contract-first
- 02.5 Consumir otros servicios con REST Client
- 02.6 Construir la imagen de contenedor del servicio

### Capítulo 03. Persistencia con Hibernate ORM y Panache
*Teoría. Sesión: `03-develop-persist`*

- 03.1 JPA e Hibernate ORM: entidades y contexto de persistencia
- 03.2 Panache: patrones Active Record y Repository
- 03.3 Relaciones entre entidades y su serialización
- 03.4 Transacciones con `@Transactional`
- 03.5 Validación, paginación y ordenamiento
- 03.6 Dev Services y gestión del esquema; conexión a PostgreSQL en AWS RDS

### Capítulo 04. Aplicaciones nativas y funciones
*Teoría. Sesión: `04-develop-native`*

- 04.1 JIT frente a AOT: arranque, memoria y rendimiento sostenido
- 04.2 GraalVM y Mandrel: supuesto de mundo cerrado
- 04.3 Compilar un ejecutable nativo, local y en contenedor
- 04.4 Funciones con Funqy
- 04.5 Cuándo conviene nativo y cuándo la JVM

### Capítulo 04B. Repaso de desarrollo
*Práctica. Sesión: `04-develop-review`*

- 04B.1 Integrar configuración, REST, OpenAPI y persistencia
- 04B.2 Ejecutar el servicio y su base de datos en la misma red de contenedores
- 04B.3 Lista de verificación de la Parte I

## Parte II. Testing

### Capítulo 05. Pruebas en Quarkus
*Teoría. Sesión: `05-demo-test`*

- 05.1 La pirámide de pruebas en microservicios
- 05.2 `@QuarkusTest` y REST Assured
- 05.3 Mocks con Mockito y Panache Mock
- 05.4 Dev Services y Testcontainers
- 05.5 Perfiles de prueba y pruebas continuas
- 05.6 Pruebas de integración con `@QuarkusIntegrationTest`

### Capítulo 06. Repaso de testing
*Práctica. Sesión: `06-test-review`*

- 06.1 Probar un sistema de varios servicios: `speaker`, `session` y `schedule`
- 06.2 Aislar dependencias remotas y de base de datos
- 06.3 Lista de verificación de la Parte II

## Parte III. Programación reactiva y eventos

### Capítulo 07. Arquitectura reactiva
*Teoría. Sesión: `07-reactive-architecture`*

- 07.1 Hilos bloqueantes frente a event loop
- 07.2 El manifiesto reactivo y Vert.x 5 como base de Quarkus 4
- 07.3 Mutiny: `Uni` y `Multi`
- 07.4 Efecto de una llamada bloqueante y uso de `@Blocking`

### Capítulo 08. Desarrollo reactivo con base de datos
*Teoría. Sesión: `08-reactive-develop`*

- 08.1 Endpoints que devuelven `Uni` y `Multi`
- 08.2 Hibernate Reactive con Panache
- 08.3 Transacciones reactivas con `@WithTransaction`
- 08.4 Composición, errores y pruebas de código reactivo

### Capítulo 09. Arquitectura dirigida por eventos con Kafka
*Teoría. Sesión: `09-reactive-eda`*

- 09.1 Eventos, comandos y acoplamiento temporal
- 09.2 Kafka: topics, particiones, offsets y grupos de consumidores
- 09.3 Producir y consumir con `@Channel` e `@Incoming`
- 09.4 Serialización, idempotencia y manejo de fallos
- 09.5 Patrones Saga y CQRS
- 09.6 Probar canales en memoria

### Capítulo 10. Repaso reactivo
*Práctica. Sesión: `10-reactive-review`*

- 10.1 Servicio reactivo completo: REST, base de datos y Kafka
- 10.2 Lista de verificación de la Parte III

## Parte IV. Seguridad

### Capítulo 11. Seguridad con JWT
*Teoría. Sesión: `11-secure-jwt`*

- 11.1 Autenticación y autorización
- 11.2 Anatomía de un JWT: claims, firma y expiración
- 11.3 Emitir y validar tokens con SmallRye JWT
- 11.4 Control de acceso con `@RolesAllowed`
- 11.5 Gestión y rotación de claves

### Capítulo 12. Inicio de sesión único con OIDC
*Teoría. Sesión: `12-secure-sso`*

- 12.1 OAuth 2.0 y OpenID Connect
- 12.2 Keycloak: realms, clientes y roles
- 12.3 Proteger un servicio con `quarkus-oidc`
- 12.4 TLS y el TLS Registry
- 12.5 Alternativa administrada: Amazon Cognito

### Capítulo 13. Repaso de seguridad
*Práctica. Sesión: `13-secure-review`*

- 13.1 Proteger el backend y su dashboard
- 13.2 CORS y probar endpoints con `@TestSecurity`
- 13.3 Lista de verificación de la Parte IV

## Parte V. Despliegue y resiliencia

### Capítulo 14. Despliegue en contenedores y Kubernetes
*Teoría. Sesión: `14-deploy-k8s-start`*

- 14.1 Imágenes de contenedor eficientes para Java
- 14.2 Objetos de Kubernetes: Deployment, Service, ConfigMap y Secret
- 14.3 Despliegue local con Podman y Docker Desktop
- 14.4 AWS: ECS y EKS
- 14.5 Otras nubes: Azure y Google Cloud
- 14.6 API Gateway y exposición de servicios

### Capítulo 15. Políticas de tolerancia a fallos
*Teoría. Sesión: `15-tolerance-policies`*

- 15.1 Por qué fallan los sistemas distribuidos: fallos en cascada
- 15.2 `@Timeout` y `@Retry`
- 15.3 `@CircuitBreaker`: estados y umbrales
- 15.4 `@Fallback` y `@Bulkhead`
- 15.5 Combinar políticas sin amplificar la carga

### Capítulo 16. Health checks
*Teoría. Sesión: `16-tolerance-health`*

- 16.1 Liveness, readiness y startup
- 16.2 Implementar checks con SmallRye Health
- 16.3 Conectar los checks con las probes de Kubernetes

### Capítulo 17. Repaso de resiliencia
*Práctica. Sesión: `17-tolerance-review`*

- 17.1 Aplicar políticas y health checks entre `session` y `speaker`
- 17.2 Provocar fallos y observar la recuperación
- 17.3 Lista de verificación de la Parte V

## Parte VI. Observabilidad

### Capítulo 18. Logging
*Teoría. Sesión: `18-monitor-logging`*

- 18.1 Los tres pilares: logs, métricas y trazas
- 18.2 Niveles, categorías y formatos
- 18.3 Logs estructurados en JSON
- 18.4 Centralizar logs: Elasticsearch y CloudWatch

### Capítulo 19. Métricas
*Teoría. Sesión: `19-monitor-metrics`*

- 19.1 Contadores, gauges y timers
- 19.2 Micrometer y métricas de negocio
- 19.3 Prometheus y Grafana
- 19.4 Métodos RED y USE; alertas útiles

### Capítulo 20. Trazas distribuidas
*Teoría. Sesión: `20-monitor-trace`*

- 20.1 Trazas, spans y propagación de contexto
- 20.2 OpenTelemetry en Quarkus 4 y el protocolo OTLP
- 20.3 Muestreo
- 20.4 Analizar trazas en Jaeger

### Capítulo 21. Repaso de observabilidad
*Práctica. Sesión: `21-monitor-review`*

- 21.1 Correlacionar logs, métricas y trazas
- 21.2 Diagnosticar un problema de punta a punta
- 21.3 Lista de verificación de la Parte VI

## Parte VII. Proyecto integrador y concurrencia moderna

### Capítulo 22. Student Management API en AWS
*Práctica. Sesión: `22-student-management-api`*

- 22.1 Diseño del dominio y del contrato
- 22.2 Implementación, validación y pruebas
- 22.3 Observabilidad del servicio
- 22.4 Entrega continua: GitHub Actions, ECR y ECS

### Capítulo 23. Virtual threads
*Teoría. Sesión: `23-async-virtual-threads`*

- 23.1 Hilos de plataforma frente a virtual threads
- 23.2 Virtual threads en Quarkus: `@RunOnVirtualThread` y activación global
- 23.3 Llamadas en paralelo
- 23.4 Recursos limitados: por qué hay que acotar la concurrencia
- 23.5 Pinning, `ThreadLocal` y tareas de CPU
- 23.6 Imperativo, reactivo o virtual threads: cómo elegir

## Parte VIII. Quarkus 4 e inteligencia artificial

### Capítulo 24. IA generativa con Amazon Bedrock
*Teoría. Sesión: `24-aws-genai-bedrock`*

- 24.1 Qué es un LLM: tokens, contexto y temperatura
- 24.2 Diseño de prompts
- 24.3 Llamar a un modelo con el SDK de Bedrock
- 24.4 Costos, latencia, privacidad y credenciales
- 24.5 Modelos locales con Ollama para desarrollo

### Capítulo 25. De Quarkus 3 a Quarkus 4
*Teoría. Sesión: `25-whats-new-quarkus`*

- 25.1 Qué cambia: Java 21 como mínimo, Vert.x 5, Jackson 3 e Hibernate ORM 8
- 25.2 Migrar un proyecto real con `quarkus update`
- 25.3 Novedades: Quarkus Data, HTTP/3 y Observation API
- 25.4 Cache de segundo nivel con eviction por peso
- 25.5 Primer contacto con LangChain4j y MCP

### Capítulo 26. Servicios de IA con LangChain4j
*Teoría. Nuevo. Sesión propuesta: `26-ai-langchain4j`*

- 26.1 De la llamada HTTP al AI Service con `@RegisterAiService`
- 26.2 Mensajes de sistema y de usuario; plantillas
- 26.3 Salida estructurada hacia records de Java
- 26.4 Memoria de conversación
- 26.5 Tools: permitir que el modelo invoque código Java
- 26.6 Respuestas en streaming y pruebas

### Capítulo 27. RAG con PostgreSQL y pgvector
*Teoría. Nuevo. Sesión propuesta: `27-ai-rag-pgvector`*

- 27.1 Límites de un LLM y cuándo usar RAG
- 27.2 Embeddings y búsqueda por similitud
- 27.3 Ingesta: carga, segmentación e indexación
- 27.4 Recuperación y generación con citas de las fuentes
- 27.5 Mejorar resultados: filtros, búsqueda híbrida y reranking

### Capítulo 28. Agentes y Model Context Protocol
*Teoría. Nuevo. Sesión propuesta: `28-ai-agents-mcp`*

- 28.1 Flujos de trabajo frente a agentes
- 28.2 Patrones: secuencial, paralelo, enrutador y supervisor
- 28.3 MCP: tools, resources y prompts
- 28.4 Crear un servidor MCP con Quarkus
- 28.5 Consumir un servidor MCP desde un agente
- 28.6 Permisos, límites y aprobación humana

### Capítulo 29. IA en producción
*Teoría. Nuevo. Sesión propuesta: `29-ai-production`*

- 29.1 Guardrails de entrada y de salida
- 29.2 Prompt injection y otros riesgos (OWASP para LLM)
- 29.3 Evaluar respuestas de forma repetible
- 29.4 Observar tokens, latencia y costos
- 29.5 Resiliencia: timeouts, fallback entre modelos y cache

## Parte IX. Proyecto final

### Capítulo 30. Smart City
*Práctica. Sesión: `comprehensive-review`*

- 30.1 Arquitectura: `parks`, `weather` y dashboard
- 30.2 Requisitos y etapas de entrega
- 30.3 Rúbrica de evaluación
- 30.4 Extensión opcional: agregar un asistente de IA

## Apéndices

- A. Migración de Quarkus 3.40 a 4.0: desarrollada en el capítulo 25
- B. Comandos esenciales de Maven, Podman, Docker y `kubectl`
- C. Guía de Ollama
- D. Glosario
- E. Respuestas a las preguntas de repaso
