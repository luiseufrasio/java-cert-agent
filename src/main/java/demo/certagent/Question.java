package demo.certagent;

import java.util.List;

/**
 * A multiple-choice exam question: "What is the result of compiling and running this program?"
 *
 * @param id          short id, e.g. "q3" or "f1" for a fused question
 * @param topic       what the question tests
 * @param code        a complete program with a class {@code Main}
 * @param options     the candidate answers
 * @param answer      index of the correct option
 * @param explanation why the answer is right (filled in by the reviewer for fused questions)
 * @param difficulty  basic, intermediate or advanced
 * @param fusedFrom   ids of the questions this one was fused from (empty for the seed questions)
 * @param verified    true when the answer key came from really running the code
 */
public record Question(String id, String topic, String code, List<String> options, int answer,
                       String explanation, String difficulty, List<String> fusedFrom, boolean verified) {

    public String correctOption() {
        return options.get(answer);
    }

    public Question withReview(String explanation, String difficulty) {
        return new Question(id, topic, code, options, answer, explanation, difficulty, fusedFrom, verified);
    }
}
