package demo.certagent.rest;

import demo.certagent.ExamTopics;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/** {@code GET /api/topics}: the official 1Z0-830 exam sections and objectives. */
@Path("topics")
@Produces(MediaType.APPLICATION_JSON)
public class TopicResource {

    @GET
    public List<ExamTopics.Section> topics() {
        return ExamTopics.SECTIONS;
    }
}
