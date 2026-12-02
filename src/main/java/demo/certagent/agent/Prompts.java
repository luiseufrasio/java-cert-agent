package demo.certagent.agent;

/** Prompt templates. Each {@code {}} is replaced by an argument of {@code LargeLanguageModel.query}. */
final class Prompts {

    private Prompts() {
    }

    /** Arguments: the exam section, the exam objective. */
    static final String GENERATE = """
            You write questions for Oracle's Java SE 21 Developer Professional exam (1Z0-830).

            Exam section: {}
            Exam objective: {}

            Write ONE new multiple-choice question that tests this objective, in the style of the real exam:
            - "title": 3 to 6 words.
            - "statement": 1 to 3 sentences that set the scene and end with the question, for example
              "What is the result?" or "Which statement is true?".
            - "code": a complete Java 21 program in one file, with a public class named Main that has a
              main method. No input, files, network, randomness or current time: the output must always
              be the same. Only when the objective cannot be shown in one runnable file (modules, jars),
              use an empty string and ask a conceptual question.
            - "options": 4 different answers. When the question asks for the result, each answer is the
              exact output, or "Compilation fails.", or the exception that is thrown.
            - "answer": the index (0 to 3) of the correct option.

            Reply with ONLY this JSON, no markdown:
            {"title": "...", "statement": "...", "code": "public class Main {\\n...\\n}", "options": ["...", "...", "...", "..."], "answer": 0}
            """;
}
