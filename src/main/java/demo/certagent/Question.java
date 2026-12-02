package demo.certagent;

import java.util.ArrayList;
import java.util.List;

/**
 * A multiple-choice question in the style of the 1Z0-830 exam.
 *
 * @param id           "s1".."s3" for the seed questions, "n1".. for the ones saved in the app;
 *                     null while it is still a draft in the editor
 * @param section      the exam section, one of {@link ExamTopics#SECTIONS}
 * @param objective    the exam objective inside the section
 * @param title        a short title, shown in the tree
 * @param statement    the question itself, e.g. "... What is the result?"
 * @param code         a Java program or snippet; may be empty for a conceptual question
 * @param options      the candidate answers
 * @param answer       index of the correct option, -1 if not chosen yet
 * @param explanations one explanation per option: why it is right or wrong
 * @param origin       seed, author (written by a person) or agent (written by the generator agent)
 */
public record Question(String id, String section, String objective, String title, String statement,
                       String code, List<String> options, int answer, List<String> explanations,
                       String origin) {

    public Question {
        code = code == null ? "" : code;
        options = options == null ? List.of() : List.copyOf(options);
        explanations = explanations == null ? List.of() : List.copyOf(explanations);
    }

    public Question withId(String newId) {
        return new Question(newId, section, objective, title, statement, code, options, answer, explanations, origin);
    }

    /** What is wrong with this question before it can be saved; empty when it is complete. */
    public List<String> problems() {
        List<String> problems = new ArrayList<>();
        if (ExamTopics.section(section).isEmpty()) problems.add("Pick an exam objective.");
        if (blank(title)) problems.add("The title is empty.");
        if (blank(statement)) problems.add("The statement is empty.");
        if (options.size() < 2 || options.size() > 6) problems.add("A question needs 2 to 6 options.");
        if (options.stream().anyMatch(Question::blank)) problems.add("An option is empty.");
        if (options.stream().map(String::strip).distinct().count() < options.size()) problems.add("Two options are the same.");
        if (answer < 0 || answer >= options.size()) problems.add("Mark the correct option.");
        if (!explanations.isEmpty() && explanations.size() != options.size()) problems.add("There must be one explanation per option.");
        return problems;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
