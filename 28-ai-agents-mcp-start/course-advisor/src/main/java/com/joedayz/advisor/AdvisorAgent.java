package com.joedayz.advisor;

// TODO (paso 5): Convertir en un servicio de IA que use las herramientas del servidor MCP "catalog"
public interface AdvisorAgent {

    String chat(String sessionId, String message);
}
