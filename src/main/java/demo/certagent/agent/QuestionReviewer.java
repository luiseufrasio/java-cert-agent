package demo.certagent.agent;

import demo.certagent.Question;

import jakarta.ai.agent.Action;
import jakarta.ai.agent.Agent;
import jakarta.ai.agent.Decision;
import jakarta.ai.agent.LargeLanguageModel;
import jakarta.ai.agent.Outcome;
import jakarta.ai.agent.Result;
import jakarta.ai.agent.Trigger;
import jakarta.ai.agent.WorkflowScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Reviews a new question before it is saved: is the marked answer right, and why is each option
 * right or wrong?
 *
 * <pre>
 * &#64;Trigger   onRequest  a ReviewRequest CDI event starts the workflow
 * &#64;Decision  complete   a statement and at least 2 options, or there is nothing to review
 * &#64;Action    run        tool call: compile and run the code                -> RunResult
 * &#64;Action    match      which option states the real result                -> Evidence
 * &#64;Action    explain    the LLM judges the question and explains each option -> ModelReview
 * &#64;Outcome   publish    the real result wins over the model's opinion       -> Review
 * </pre>
 *
 * Phases run in declaration order, and each one receives the earlier results by type.
 */
@Agent(name = "QuestionReviewer",
        description = "Checks the answer of a new exam question by running its code, and explains every option.")
@WorkflowScoped
public class QuestionReviewer {

    private static final Logger LOG = Logger.getLogger(QuestionReviewer.class.getName());
    private static final String LETTERS = "ABCDEF";

    @Inject
    LargeLanguageModel model;

    @Inject
    JavaRunner runner;

    @Inject
    AgentResults results;

    @Trigger
    void onRequest(ReviewRequest request) {
        LOG.info(() -> "[TRIGGER]  review \"" + request.question().title() + "\"");
    }

    @Decision
    Result complete(ReviewRequest request) {
        Question q = request.question();
        boolean ok = q.statement() != null && !q.statement().isBlank()
                && q.options().stream().filter(o -> !o.isBlank()).count() >= 2;
        LOG.info(() -> "[DECISION] complete enough to review: " + ok);
        if (!ok) {
            results.put(request.id(), new Rejected("Write the statement and at least two options first."));
        }
        return new Result(ok, ok ? "ok" : "incomplete");
    }

    @Action
    RunResult run(ReviewRequest request) {
        String code = request.question().code();
        if (!runner.runnable(code)) {
            LOG.info("[ACTION]   no complete program to run");
            return RunResult.notRun();
        }
        RunResult result = runner.run(code);
        LOG.info(() -> "[ACTION]   ran the code on Java 21: " + result.kind() + " " + result.describe());
        return result;
    }

    @Action
    Evidence match(ReviewRequest request, RunResult run) {
        Evidence evidence = Evidence.of(run, request.question().statement(), request.question().options());
        LOG.info(() -> "[ACTION]   option that states the real result: "
                + (evidence.matchingOption() >= 0 ? LETTERS.charAt(evidence.matchingOption()) : "none"));
        return evidence;
    }

    @Action
    ModelReview explain(ReviewRequest request, Evidence evidence) {
        Question q = request.question();
        long start = System.currentTimeMillis();
        String reply = model.query(Prompts.REVIEW,
                q.objective(), q.statement(), q.code().isBlank() ? "(no code)" : q.code(),
                lettered(q.options()), q.answer() >= 0 ? String.valueOf(LETTERS.charAt(q.answer())) : "nothing",
                facts(evidence), explanationShape(q.options().size()));
        ModelReview review = ModelReview.parse(reply, q.options().size());
        LOG.info(() -> "[ACTION]   the LLM explained the options in " + (System.currentTimeMillis() - start)
                + " ms; it believes the answer is "
                + (review.correctOption() >= 0 ? LETTERS.charAt(review.correctOption()) : "?"));
        return review;
    }

    @Outcome
    void publish(ReviewRequest request, Evidence evidence, ModelReview opinion) {
        // The JVM wins over the model: when running the code settles it, the model's pick is ignored.
        int right = evidence.conclusive() ? evidence.matchingOption() : opinion.correctOption();
        String feedback = opinion.feedback();
        if (evidence.conclusive() && opinion.correctOption() != right) {
            // The model disagrees with the JVM, so its feedback would argue for the wrong answer.
            feedback = (right >= 0 ? "Running the code shows that option " + LETTERS.charAt(right) + " is correct"
                    : "Running the code shows that no option states the real result")
                    + (opinion.correctOption() >= 0 ? ", but the model believed it was " + LETTERS.charAt(opinion.correctOption()) : "")
                    + ". Check the explanations below: the model may have explained the wrong answer.";
        }
        Review review = new Review(right >= 0 && right == request.question().answer(),
                evidence.conclusive() ? "run" : "model", evidence.run().describe(), right,
                feedback, opinion.explanations());
        LOG.info(() -> "[OUTCOME]  marked answer correct: " + review.correct() + " (checked by " + review.checkedBy() + ")");
        results.put(request.id(), review);
    }

    private static String lettered(List<String> options) {
        return IntStream.range(0, options.size())
                .mapToObj(i -> LETTERS.charAt(i) + ") " + options.get(i))
                .collect(Collectors.joining("\n"));
    }

    /** {"A": "...", "B": "...", ...}: one key per option, so a small model cannot merge them. */
    private static String explanationShape(int options) {
        return IntStream.range(0, options)
                .mapToObj(i -> "\"" + LETTERS.charAt(i) + "\": \"...\"")
                .collect(Collectors.joining(", ", "{", "}"));
    }

    private static String facts(Evidence evidence) {
        RunResult run = evidence.run();
        if (run.kind() == RunResult.Kind.NOT_RUN) {
            return "none, the code is not a complete program with a public class Main and a main method.";
        }
        String what = switch (run.kind()) {
            case OUTPUT -> run.detail().isBlank() ? "it compiles and prints nothing." : "it compiles and prints:\n" + run.detail();
            case COMPILE_ERROR -> "it does NOT compile: " + run.detail();
            case EXCEPTION -> "it compiles, then throws " + run.detail() + ".";
            case TIMEOUT -> "it compiles but never ends.";
            case NOT_RUN -> "";
        };
        if (evidence.matchingOption() >= 0) {
            return what + "\nSo the correct option is " + LETTERS.charAt(evidence.matchingOption()) + ".";
        }
        return what + "\nNo option states this result" + (evidence.noneIsRight()
                ? ", so NONE of the options is correct: tell the author to add the real result as an option."
                : ".");
    }
}
