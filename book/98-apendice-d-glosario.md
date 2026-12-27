# Apéndice D. Glosario

| Término | Significado |
|----------------------|--------------------------------------------------|
| **Access token** | Credencial de corta vida que se envía a los servicios. |
| **Agente** | Programa en el que un modelo decide los pasos y las herramientas. |
| **AOT** | Compilación anticipada, antes de ejecutar. |
| **Bean** | Objeto que crea y administra CDI. |
| **BOM** | Lista de versiones compatibles que se importa en Maven. |
| **Bulkhead** | Límite de llamadas simultáneas a una dependencia. |
| **Cardinalidad** | Número de valores distintos de una etiqueta. |
| **CDI** | Especificación de Jakarta para la inyección de dependencias. |
| **Circuit breaker** | Política que deja de llamar a un servicio que está fallando. |
| **Claim** | Dato incluido en un token sobre el usuario. |
| **Consistencia eventual** | Los datos coinciden tras un tiempo, no al instante. |
| **CORS** | Reglas del navegador para llamar a otro origen. |
| **CQRS** | Separación entre el modelo que escribe y el que lee. |
| **Dead letter queue** | Topic donde se apartan los mensajes que no se pudieron procesar. |
| **Dev Services** | Contenedores que Quarkus inicia en desarrollo y pruebas. |
| **Embedding** | Lista de números que representa el significado de un texto. |
| **Event loop** | Hilo que atiende muchos eventos sin bloquearse. |
| **Extensión** | Biblioteca adaptada a Quarkus. |
| **Fallback** | Respuesta alternativa ante un fallo. |
| **Guardrail** | Código que revisa lo que entra o sale de un modelo. |
| **Idempotente** | Que puede repetirse sin cambiar el resultado. |
| **JIT** | Compilación durante la ejecución. |
| **JWT** | Token firmado con datos en formato JSON. |
| **Lag** | Mensajes que un consumidor tiene pendientes. |
| **Liveness** | Comprobación que decide si hay que reiniciar. |
| **LLM** | Modelo de lenguaje que genera texto a partir de otro. |
| **MCP** | Protocolo abierto para ofrecer herramientas y datos a aplicaciones de IA. |
| **Mock** | Objeto que simula una dependencia en las pruebas. |
| **N+1** | Una consulta para la lista y otra por cada elemento. |
| **Offset** | Posición de un mensaje en una partición. |
| **OIDC** | Capa de identidad sobre OAuth 2.0. |
| **OTLP** | Protocolo de OpenTelemetry para enviar telemetría. |
| **Outbox** | Patrón para guardar y publicar de forma fiable. |
| **Panache** | Capa que simplifica Hibernate en Quarkus. |
| **Partición** | División de un topic; dentro de ella se conserva el orden. |
| **Percentil** | Valor por debajo del cual queda un porcentaje de los casos. |
| **pgvector** | Extensión de PostgreSQL para guardar y comparar embeddings. |
| **Pinning** | Situación en que un virtual thread no puede liberar su carrier. |
| **Prompt** | Texto que recibe el modelo: instrucciones, datos y pregunta. |
| **Prompt injection** | Texto que intenta cambiar las instrucciones del modelo. |
| **RAG** | Buscar información relevante y dársela al modelo antes de responder. |
| **Readiness** | Comprobación que decide si se envía tráfico. |
| **Realm** | Espacio aislado de usuarios en Keycloak. |
| **Saga** | Operación entre servicios con pasos y compensaciones. |
| **Span** | Un paso dentro de una traza. |
| **SSO** | Un solo inicio de sesión para varias aplicaciones. |
| **Temperatura** | Ajuste de la variedad en las respuestas de un modelo. |
| **Token (IA)** | Trozo de texto que procesa un modelo, y unidad de cobro. |
| **Tool** | Función que un modelo puede pedir que se ejecute. |
| **Traza** | Recorrido completo de una petición. |
| **Uni y Multi** | Tipos de Mutiny para un resultado y para una secuencia. |
| **Virtual thread** | Hilo ligero administrado por la JVM. |
