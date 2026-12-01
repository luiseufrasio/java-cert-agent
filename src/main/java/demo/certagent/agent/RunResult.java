package demo.certagent.agent;

/**
 * What really happened when the program was compiled and run.
 *
 * @param kind   OUTPUT, COMPILE_ERROR, EXCEPTION or TIMEOUT
 * @param detail the printed output, the exception's simple name, or the compiler message
 */
public record RunResult(Kind kind, String detail) {

    public enum Kind { OUTPUT, COMPILE_ERROR, EXCEPTION, TIMEOUT }

    /** The answer option that describes this result, in exam wording. */
    public String asOption() {
        return switch (kind) {
            case OUTPUT -> detail.isBlank() ? "Nothing is printed." : detail;
            case COMPILE_ERROR -> "Compilation fails.";
            case EXCEPTION -> detail + " is thrown.";
            case TIMEOUT -> "The program never ends.";
        };
    }
}
