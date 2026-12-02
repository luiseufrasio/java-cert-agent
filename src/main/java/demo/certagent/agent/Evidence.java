package demo.certagent.agent;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What running the code proves about the options.
 *
 * @param run            what happened when the code was compiled and run
 * @param matchingOption the option that states the real result, or -1 if none does (or nothing ran)
 * @param noneIsRight    the question asks for the result, the code ran, and no option states what
 *                       really happened: then no option can be the right answer
 */
public record Evidence(RunResult run, int matchingOption, boolean noneIsRight) {

    private static final Pattern ASKS_FOR_RESULT =
            Pattern.compile("\\b(result|output|print|prints|printed|displayed)\\b", Pattern.CASE_INSENSITIVE);

    /** True when running the code settles which option is right (or that none is). */
    public boolean conclusive() {
        return matchingOption >= 0 || noneIsRight;
    }

    /** Finds the option that states the real result. */
    public static Evidence of(RunResult run, String statement, List<String> options) {
        for (int i = 0; i < options.size(); i++) {
            if (states(options.get(i), run)) {
                return new Evidence(run, i, false);
            }
        }
        boolean ran = run.kind() != RunResult.Kind.NOT_RUN;
        return new Evidence(run, -1, ran && statement != null && ASKS_FOR_RESULT.matcher(statement).find());
    }

    private static boolean states(String option, RunResult run) {
        String text = normalize(option);
        String lower = text.toLowerCase(Locale.ROOT);
        return switch (run.kind()) {
            case OUTPUT -> run.detail().isBlank()
                    ? lower.contains("nothing is printed") || lower.contains("no output")
                    : text.equals(normalize(run.detail()))
                      || unquote(text).equals(normalize(run.detail()))
                      || (!run.detail().contains("\n") && text.contains("\"" + run.detail().strip() + "\""));
            case COMPILE_ERROR -> lower.contains("compil") && (lower.contains("fail") || lower.contains("error")
                    || lower.contains("not compile"));
            case EXCEPTION -> text.contains(run.detail());
            case TIMEOUT -> lower.contains("never") || lower.contains("infinite");
            case NOT_RUN -> false;
        };
    }

    private static String normalize(String s) {
        return s == null ? "" : s.replace("\r", "").strip().replaceAll("\\s+", " ");
    }

    private static String unquote(String s) {
        return s.length() > 1 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
    }
}
