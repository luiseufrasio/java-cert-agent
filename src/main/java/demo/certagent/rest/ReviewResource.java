package demo.certagent.rest;

import demo.certagent.Question;
import demo.certagent.agent.AgentResults;
import demo.certagent.agent.Rejected;
import demo.certagent.agent.Review;
import demo.certagent.agent.ReviewRequest;

import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/** {@code POST /api/reviews}: asks the reviewer agent to check a question before it is saved. */
@Path("reviews")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class ReviewResource {

    private static final Logger LOG = Logger.getLogger(ReviewResource.class.getName());
    private static final int ATTEMPTS = 3;

    @Inject
    Event<ReviewRequest> trigger;

    @Inject
    AgentResults results;

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response review(Question question) {
        if (question == null) {
            return Response.status(400).entity(Map.of("error", "No question in the request.")).build();
        }
        String id = UUID.randomUUID().toString();

        String lastError = "no attempt made";
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                trigger.fire(new ReviewRequest(id, question));
            } catch (RuntimeException e) {
                lastError = e.getMessage();
                LOG.log(Level.WARNING, "attempt " + attempt + " failed: " + e);
                continue;
            }
            Optional<Rejected> rejected = results.take(id, Rejected.class);
            if (rejected.isPresent()) {
                return Response.status(422).entity(Map.of("error", rejected.get().reason())).build();
            }
            Optional<Review> review = results.take(id, Review.class);
            if (review.isPresent()) {
                return Response.ok(review.get()).build();
            }
        }
        return Response.status(502).entity(Map.of("error", "The reviewer agent did not produce a review ("
                + lastError + "). Try again.")).build();
    }
}
