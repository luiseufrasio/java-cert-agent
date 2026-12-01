package demo.certagent.agent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the answer options with the correct one taken from the real run, never from the model.
 * The model's candidates are only used as wrong answers, and any candidate that is actually right
 * is dropped, so a question can never have two correct options.
 */
final class AnswerKey {

    private static final Pattern EXCEPTION = Pattern.compile("([A-Z]\\w*(?:Exception|Error))");
    private static final List<String> FILLERS =
            List.of("Compilation fails.", "An exception is thrown.", "Nothing is printed.");

    private AnswerKey() {
    }

    /** Four options; the correct one is {@code run.asOption()}. */
    static List<String> options(Draft draft, RunResult run) {
        String correct = run.asOption();
        Set<String> wrong = new LinkedHashSet<>();
        for (String candidate : draft.options()) {
            if (!isAlsoCorrect(candidate, run) && !candidate.isBlank()) {
                wrong.add(candidate);
            }
        }
        for (String filler : FILLERS) {
            if (wrong.size() >= 3) break;
            if (!isAlsoCorrect(filler, run)) wrong.add(filler);
        }
        List<String> options = new ArrayList<>(wrong).subList(0, Math.min(3, wrong.size()));
        options = new ArrayList<>(options);
        options.add(correct);
        Collections.shuffle(options);
        return List.copyOf(options);
    }

    private static boolean isAlsoCorrect(String candidate, RunResult run) {
        String text = normalize(candidate);
        if (text.equals(normalize(run.asOption()))) return true;
        Matcher exception = EXCEPTION.matcher(candidate);
        return switch (run.kind()) {
            case COMPILE_ERROR -> text.contains("compil");
            case EXCEPTION -> text.equals("an exception is thrown")
                    || exception.find() && exception.group(1).equals(run.detail());
            case OUTPUT -> run.detail().isBlank() && text.contains("nothing is printed");
            case TIMEOUT -> text.contains("never ends") || text.contains("infinite");
        };
    }

    private static String normalize(String s) {
        return s.replace("`", "").replace("\"", "").replaceAll("\\s+", " ").strip()
                .replaceAll("\\.$", "").toLowerCase(Locale.ROOT);
    }
}
