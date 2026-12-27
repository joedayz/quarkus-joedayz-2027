package com.joedayz.ai;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Estos tests reemplazan el modelo: no usan la red, no cuestan dinero y siempre dan el mismo resultado.
 */
@QuarkusTest
class AssistantResourceTest {

    @InjectMock
    ChatModel model;

    @Test
    void executesTheToolRequestedByTheModel() {
        AiMessage toolCall = AiMessage.from(ToolExecutionRequest.builder()
                .id("1")
                .name("availableSeats")
                .arguments("{\"courseCode\": \"IA-401\"}")
                .build());
        when(model.chat(any(ChatRequest.class)))
                .thenReturn(response(toolCall))
                .thenReturn(response(AiMessage.from("Quedan 3 vacantes.")));

        ask("tools", "Quedan vacantes en IA-401?").body(is("Quedan 3 vacantes."));

        ArgumentCaptor<ChatRequest> requests = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model, times(2)).chat(requests.capture());
        String secondRequest = requests.getAllValues().get(1).messages().toString();
        assertTrue(secondRequest.contains("Quedan 3 vacantes en IA-401"), secondRequest);
    }

    @Test
    void remembersEachSessionSeparately() {
        when(model.chat(any(ChatRequest.class))).thenReturn(response(AiMessage.from("Hola")));

        ask("ana", "Me llamo Ana");
        ask("luis", "Me llamo Luis");
        ask("ana", "Como me llamo?");

        ArgumentCaptor<ChatRequest> requests = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model, times(3)).chat(requests.capture());
        String lastRequest = requests.getAllValues().get(2).messages().toString();
        assertTrue(lastRequest.contains("Me llamo Ana"));
        assertEquals(-1, lastRequest.indexOf("Me llamo Luis"));
    }

    @Test
    void mapsTheAnswerToARecord() {
        when(model.chat(any(ChatRequest.class))).thenReturn(response(AiMessage.from("""
                {"sentiment": "NEGATIVE", "summary": "El audio fallo", "requiresAttention": true}
                """)));

        given().contentType(ContentType.TEXT).body("El audio fallo toda la clase")
                .when().post("/assistant/reviews")
                .then().statusCode(200)
                .body("sentiment", is("NEGATIVE"))
                .body("requiresAttention", is(true));
    }

    private static io.restassured.response.ValidatableResponse ask(String session, String question) {
        return given().contentType(ContentType.TEXT).body(question)
                .when().post("/assistant/" + session)
                .then().statusCode(200);
    }

    private static ChatResponse response(AiMessage message) {
        return ChatResponse.builder().aiMessage(message).build();
    }
}
