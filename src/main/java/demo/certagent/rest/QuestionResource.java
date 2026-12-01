package demo.certagent.rest;

import demo.certagent.Question;
import demo.certagent.QuestionBank;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/** {@code GET /api/questions}: the seed questions and the fused ones. */
@Path("questions")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class QuestionResource {

    @Inject
    QuestionBank bank;

    @GET
    public List<Question> questions() {
        return bank.all();
    }
}
