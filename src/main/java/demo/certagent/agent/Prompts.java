package demo.certagent.agent;

/**
 * Prompt templates. {@code {}} is the positional placeholder of {@code LargeLanguageModel.query}.
 */
final class Prompts {

    private Prompts() {
    }

    /** Parameter: the source questions, as text. */
    static final String FUSE = """
            You write trick questions for the Java 21 OCP exam (1Z0-830).
            Each question shows a complete program and asks: "What is the result of compiling and running it?"

            Combine the questions below into ONE new, harder question. Its program must use the traps of
            ALL of them at once, and the traps should interact. Do not just paste the programs together.

            PROGRAM RULES:
            - One file with a class named Main that has a main method. Only java.* imports. At most 25 lines.
            - Deterministic: no input, randomness, current time, hashCode or threads.
            - It prints at most 3 short lines, or does not compile, or throws an exception.
            - No comments in the code.

            Give 4 different candidate answers: the real result and 3 plausible traps. Each answer is the exact
            printed output, or "Compilation fails.", or "<ExceptionName> is thrown.".
            "answer" is the index (0 to 3) of the correct option.

            Answer ONLY with a JSON object in this shape:
            {"topic": "short title naming the combined traps", "code": "public class Main {\\n...\\n}", "options": ["...", "...", "...", "..."], "answer": 0}

            QUESTIONS TO COMBINE:
            {}
            """;

    /** Parameters: the verified result, the rules of the source questions, then the program. */
    static final String REVIEW = """
            A Java exam question shows this program and asks for the result of compiling and running it.
            The program was really compiled and run on Java 21, and the result was: {}

            It was built from questions about these rules:
            {}

            Reply in exactly this format, nothing else:
            DIFFICULTY: basic, intermediate or advanced
            EXPLANATION: 2 to 4 sentences that walk through the program and show why it gives exactly
            that result, naming each rule involved. Never contradict the real result above.

            PROGRAM:
            {}
            """;
}
