package demo.certagent.agent;

import demo.certagent.Question;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonException;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;

import java.io.StringReader;
import java.util.List;
import java.util.Locale;

/** The question the generator agent wrote, before a person reviews and saves it. */
public record Draft(String title, String statement, String code, List<String> options, int answer) {

    /** Parses the model's reply. Small local models like to wrap the JSON in ```json fences. */
    public static Draft parse(String reply) {
        int start = reply == null ? -1 : reply.indexOf('{');
        int end = reply == null ? -1 : reply.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("no JSON object in the model's reply");
        }
        try (JsonReader reader = Json.createReader(new StringReader(reply.substring(start, end + 1)))) {
            JsonObject json = reader.readObject();
            String statement = json.getString("statement", "").strip();
            if (statement.isEmpty()) {
                throw new IllegalArgumentException("the question has no statement");
            }
            if (!(json.get("options") instanceof JsonArray array) || array.size() < 2) {
                throw new IllegalArgumentException("options is not a list of answers");
            }
            List<String> options = array.stream()
                    .filter(JsonString.class::isInstance)
                    .map(v -> ((JsonString) v).getString().strip())
                    .toList();
            // Small models sometimes repeat an answer; the resource retries with a fresh workflow.
            if (options.stream().map(o -> o.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT)).distinct().count()
                    < options.size()) {
                throw new IllegalArgumentException("the options are not all different");
            }
            int answer = json.get("answer") instanceof JsonNumber n ? n.intValue() : -1;
            return new Draft(json.getString("title", "New question").strip(), statement,
                    json.getString("code", "").replace("\r\n", "\n").strip(), options,
                    answer >= 0 && answer < options.size() ? answer : -1);
        } catch (JsonException | ClassCastException e) {
            throw new IllegalArgumentException("the model's JSON is not usable: " + e.getMessage(), e);
        }
    }

    /** The draft as an unsaved question: no id and no explanations yet. */
    public Question toQuestion(GenerationRequest request) {
        return new Question(null, request.section(), request.objective(), title, statement, code,
                options, answer, List.of(), "agent");
    }
}
