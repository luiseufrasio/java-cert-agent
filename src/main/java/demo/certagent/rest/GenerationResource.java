package demo.certagent.rest;

import demo.certagent.ExamTopics;
import demo.certagent.Question;
import demo.certagent.agent.AgentResults;
import demo.certagent.agent.GenerationRequest;
import demo.certagent.agent.Review;

import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * {@code POST /api/generations}: asks the generator agent for a new question on one exam objective. The
 * answer has the draft and, when the reviewer agent ran too, its review.
 */
@Path("generations")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class GenerationResource {

    private static final Logger LOG = Logger.getLogger(GenerationResource.class.getName());
    private static final int ATTEMPTS = 3;

    @Inject
    Event<GenerationRequest> trigger;

    @Inject
    AgentResults results;

    public record GenerationBody(String objective) {
    }

    /**
     * Fires the agent. {@code Event.fire} is synchronous: the whole workflow, LLM call included, has
     * finished when it returns. A small model sometimes writes broken JSON, so a failed attempt is
     * retried with a fresh workflow, and so with a fresh conversation.
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response generate(GenerationBody body) {
        String objective = body == null ? null : body.objective();
        Optional<ExamTopics.Section> section = ExamTopics.sectionOf(objective);
        if (section.isEmpty()) {
            return Response.status(400).entity(Map.of("error", "Pick one of the official exam objectives.")).build();
        }
        String id = UUID.randomUUID().toString();

        String lastError = "no attempt made";
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                trigger.fire(new GenerationRequest(id, section.get().name(), objective));
            } catch (RuntimeException e) {
                lastError = e.getMessage();
                LOG.log(Level.WARNING, "attempt " + attempt + " failed: " + e);
                continue;
            }
            Optional<Question> question = results.take(id, Question.class);
            if (question.isPresent()) {
                Map<String, Object> response = new HashMap<>();
                response.put("question", question.get());
                results.take(id, Review.class).ifPresent(review -> response.put("review", review));
                return Response.ok(response).build();
            }
        }
        return Response.status(502).entity(Map.of("error", "The model did not write a usable question ("
                + lastError + "). Try again.")).build();
    }
}
