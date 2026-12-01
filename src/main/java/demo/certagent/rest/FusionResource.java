package demo.certagent.rest;

import demo.certagent.Question;
import demo.certagent.QuestionBank;
import demo.certagent.agent.FusionRequest;
import demo.certagent.agent.FusionResults;

import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/** {@code POST /api/fusions}: asks the agent to fuse the selected questions into a new one. */
@Path("fusions")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class FusionResource {

    private static final Logger LOG = Logger.getLogger(FusionResource.class.getName());
    private static final int ATTEMPTS = 3;

    @Inject
    QuestionBank bank;

    @Inject
    Event<FusionRequest> trigger;

    @Inject
    FusionResults results;

    public record FusionBody(List<String> ids) {
    }

    /**
     * Fires the agent. {@code Event.fire} is synchronous: the whole workflow, LLM calls included,
     * has finished when it returns. A small model sometimes writes broken JSON, so a failed attempt
     * is retried with a fresh workflow (and so a fresh conversation).
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response fuse(FusionBody body) {
        List<Question> sources = body == null || body.ids() == null ? List.of()
                : body.ids().stream().map(bank::find).flatMap(Optional::stream).toList();
        String id = bank.nextFusedId();

        String lastError = "no attempt made";
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                trigger.fire(new FusionRequest(id, sources));
                lastError = "the generated program never ended";
            } catch (RuntimeException e) {
                lastError = e.getMessage();
                LOG.log(Level.WARNING, "attempt " + attempt + " failed: " + e, e);
            }
            FusionResults.Result result = results.take(id);
            if (result instanceof FusionResults.Fused fused) {
                return Response.ok(fused.question()).build();
            }
            if (result instanceof FusionResults.Rejected rejected) {
                return Response.status(422).entity(Map.of("error", rejected.reason())).build();
            }
        }
        return Response.status(502).entity(Map.of("error", "The model did not produce a usable question ("
                + lastError + "). Try again.")).build();
    }
}
