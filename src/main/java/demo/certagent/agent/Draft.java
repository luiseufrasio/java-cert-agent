package demo.certagent.agent;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;

import java.io.StringReader;
import java.util.List;

/**
 * What the model proposes: a topic, a program, candidate answers and which one it believes is
 * right ({@code modelAnswer}, -1 if it gave none).
 */
public record Draft(String topic, String code, List<String> options, int modelAnswer) {

    /** Parses the model's reply. Small local models like to wrap JSON in ```json fences. */
    public static Draft parse(String reply) {
        int start = reply == null ? -1 : reply.indexOf('{');
        int end = reply == null ? -1 : reply.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("no JSON object in the model's reply");
        }
        try (JsonReader reader = Json.createReader(new StringReader(reply.substring(start, end + 1)))) {
            JsonObject json = reader.readObject();
            String code = json.getString("code").replace("\r\n", "\n").strip();
            if (!code.contains("class Main")) {
                throw new IllegalArgumentException("the program has no class Main");
            }
            if (!(json.get("options") instanceof JsonArray options) || options.size() < 2) {
                throw new IllegalArgumentException("options is not a list of answers");
            }
            List<String> answers = options.stream()
                    .filter(JsonString.class::isInstance)
                    .map(v -> ((JsonString) v).getString().replaceAll("[<>]", "").strip())
                    .toList();
            int modelAnswer = json.containsKey("answer") && json.get("answer") instanceof jakarta.json.JsonNumber n
                    ? n.intValue() : -1;
            return new Draft(json.getString("topic", "Fused question"), code, answers,
                    modelAnswer >= 0 && modelAnswer < answers.size() ? modelAnswer : -1);
        } catch (jakarta.json.JsonException | ClassCastException | NullPointerException e) {
            throw new IllegalArgumentException("the model's JSON is not usable: " + e.getMessage(), e);
        }
    }
}
