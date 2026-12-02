package demo.certagent.agent;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonException;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the LLM says about the question.
 *
 * @param correctOption the option the model believes is correct, -1 if it gave none
 * @param feedback      a few sentences for the author
 * @param explanations  one explanation per option
 */
public record ModelReview(int correctOption, String feedback, List<String> explanations) {

    public static ModelReview parse(String reply, int optionCount) {
        int start = reply == null ? -1 : reply.indexOf('{');
        int end = reply == null ? -1 : reply.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("no JSON object in the model's reply");
        }
        try (JsonReader reader = Json.createReader(new StringReader(reply.substring(start, end + 1)))) {
            JsonObject json = reader.readObject();
            String letter = json.get("correct") instanceof JsonString s ? s.getString().strip().toUpperCase(Locale.ROOT) : "";
            int correct = letter.isEmpty() ? -1 : letter.charAt(0) - 'A';
            List<String> explanations = new ArrayList<>();
            for (int i = 0; i < optionCount; i++) {
                explanations.add(explanation(json.get("explanations"), i));
            }
            if (explanations.stream().filter(String::isEmpty).count() * 2 > optionCount) {
                throw new IllegalArgumentException("the model explained fewer than half of the options");
            }
            return new ModelReview(correct >= 0 && correct < optionCount ? correct : -1,
                    json.getString("feedback", "").strip(), explanations);
        } catch (JsonException | ClassCastException e) {
            throw new IllegalArgumentException("the model's JSON is not usable: " + e.getMessage(), e);
        }
    }

    /** Accepts {"A": "...", ...} as asked, and also a plain list, which small models sometimes send. */
    private static String explanation(JsonValue explanations, int index) {
        JsonValue value = null;
        if (explanations instanceof JsonObject byLetter) {
            value = byLetter.get(String.valueOf((char) ('A' + index)));
        } else if (explanations instanceof JsonArray list && index < list.size()) {
            value = list.get(index);
        }
        String text = value instanceof JsonString s ? s.getString().strip() : "";
        return text.replaceFirst("^[A-F][).:]\\s+", "");   // "B) Wrong..." -> "Wrong..."
    }
}
