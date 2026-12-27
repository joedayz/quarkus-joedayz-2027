package com.joedayz.ai;

import java.util.List;

import org.jboss.resteasy.reactive.RestQuery;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.service.Result;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/ask")
@Produces(MediaType.APPLICATION_JSON)
public class AskResource {

    public record Match(double score, String source, String text) {
    }

    @Inject
    AcademyExpert expert;

    @Inject
    ContentRetriever retriever;

    @GET
    public Answer ask(@RestQuery String question) {
        Result<String> result = expert.answer(requireText(question));
        boolean answered = result.sources() != null && !AcademyExpert.NO_ANSWER.equals(result.content());
        List<String> sources = answered
                ? result.sources().stream().map(AskResource::source).distinct().toList()
                : List.of();
        return new Answer(result.content(), sources);
    }

    /** Muestra que fragmentos se recuperan, sin llamar al modelo de chat. */
    @GET
    @Path("/matches")
    public List<Match> matches(@RestQuery String question) {
        return retriever.retrieve(Query.from(requireText(question))).stream()
                .map(content -> new Match(
                        (Double) content.metadata().get(ContentMetadata.SCORE),
                        source(content),
                        content.textSegment().text()))
                .toList();
    }

    private static String requireText(String question) {
        if (question == null || question.isBlank()) {
            throw new BadRequestException("Falta el parametro question");
        }
        return question;
    }

    private static String source(Content content) {
        TextSegment segment = content.textSegment();
        return segment.metadata().getString(DocumentIngestor.SOURCE);
    }
}
