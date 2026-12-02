package demo.certagent.agent;

/**
 * What really happened when the program was compiled and run.
 *
 * @param kind   OUTPUT, COMPILE_ERROR, EXCEPTION, TIMEOUT, or NOT_RUN when there is no complete program
 * @param detail the printed output, the exception's simple name, or the compiler message
 */
public record RunResult(Kind kind, String detail) {

    public enum Kind { OUTPUT, COMPILE_ERROR, EXCEPTION, TIMEOUT, NOT_RUN }

    public static RunResult notRun() {
        return new RunResult(Kind.NOT_RUN, "");
    }

    /** The result in the words an exam option would use. */
    public String describe() {
        return switch (kind) {
            case OUTPUT -> detail.isBlank() ? "Nothing is printed." : detail;
            case COMPILE_ERROR -> "Compilation fails (" + detail + ")";
            case EXCEPTION -> detail + " is thrown.";
            case TIMEOUT -> "The program never ends.";
            case NOT_RUN -> "";
        };
    }
}
