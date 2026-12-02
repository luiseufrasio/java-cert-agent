package demo.certagent.rest;

import demo.certagent.Question;
import demo.certagent.QuestionBank;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Map;

/** {@code GET /api/questions} lists the questions; {@code POST /api/questions} saves a new one. */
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

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response save(Question question) {
        if (question == null) {
            return Response.status(400).entity(Map.of("error", "No question in the request.")).build();
        }
        List<String> problems = question.problems();
        if (!problems.isEmpty()) {
            return Response.status(400).entity(Map.of("error", String.join(" ", problems))).build();
        }
        String origin = "agent".equals(question.origin()) ? "agent" : "author";
        Question toSave = new Question(null, question.section(), question.objective(), question.title().strip(),
                question.statement().strip(), question.code().strip(), question.options(), question.answer(),
                question.explanations(), origin);
        return Response.status(201).entity(bank.save(toSave)).build();
    }
}
