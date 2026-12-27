package com.joedayz.ai;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class AskResourceTest {

    @InjectMock
    ChatModel model;

    @Test
    void retrievesTheRelevantFragment() {
        given().queryParam("question", "devoluciones despues de la segunda sesion")
                .when().get("/ask/matches")
                .then().statusCode(200)
                .body("[0].source", is("reglamento.md"))
                .body("[0].text", containsString("no hay devoluciones"));
    }

    @Test
    void sendsTheFragmentsToTheModelAndReturnsTheSources() {
        when(model.chat(any(ChatRequest.class))).thenReturn(
                ChatResponse.builder().aiMessage(AiMessage.from("Si, en dos cuotas.")).build());

        given().queryParam("question", "pagar cuotas intereses tarjeta transferencia")
                .when().get("/ask")
                .then().statusCode(200)
                .body("text", is("Si, en dos cuotas."))
                .body("sources", hasItem("preguntas-frecuentes.md"));

        ArgumentCaptor<ChatRequest> request = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model).chat(request.capture());
        assertTrue(request.getValue().messages().toString().contains("dos cuotas sin intereses"));
    }

    @Test
    void rejectsAnEmptyQuestion() {
        given().when().get("/ask").then().statusCode(400);
    }
}
