package demo.certagent.agent;

import demo.certagent.Question;
import demo.certagent.QuestionBank;

import jakarta.ai.agent.Action;
import jakarta.ai.agent.Agent;
import jakarta.ai.agent.Decision;
import jakarta.ai.agent.LargeLanguageModel;
import jakarta.ai.agent.Outcome;
import jakarta.ai.agent.Trigger;
import jakarta.ai.agent.WorkflowScoped;
import jakarta.inject.Inject;

import java.util.Locale;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Second agent, composed with the first one through a CDI event: it explains a fused question and
 * rates its difficulty. It runs in its own workflow, so it gets a fresh LLM conversation.
 *
 * <pre>
 * &#64;Trigger   onFused     a QuestionFused CDI event, fired by FusionAgent
 * &#64;Action    review      the LLM explains the verified result               -> Review
 * &#64;Decision  consistent  the explanation must mention the real result
 * &#64;Outcome   store       the question gets its explanation and difficulty
 * </pre>
 */
@Agent(name = "ReviewerAgent", description = "Explains a fused question and rates its difficulty.")
@WorkflowScoped
public class ReviewerAgent {

    private static final Logger LOG = Logger.getLogger(ReviewerAgent.class.getName());
    private static final Pattern DIFFICULTY = Pattern.compile("(?i)DIFFICULTY:\\s*\\**\\s*(basic|intermediate|advanced)");
    private static final Pattern SAYS_NO_COMPILE =
            Pattern.compile("(does not|doesn't|fails to|won't|cannot) compile|compil\\w* (error|fail)");
    private static final Pattern EXPLANATION = Pattern.compile("(?is)EXPLANATION:\\s*\\**\\s*(.+)");

    @Inject
    LargeLanguageModel model;

    @Inject
    QuestionBank bank;

    @Inject
    FusionResults results;

    public record Review(String difficulty, String explanation) {
    }

    @Trigger
    void onFused(QuestionFused event) {
        LOG.info(() -> "[TRIGGER]  review " + event.question().id());
    }

    @Action
    Review review(QuestionFused event) {
        Question q = event.question();
        String rules = event.sources().stream().map(s -> "- " + s.topic() + ": " + s.explanation())
                .collect(Collectors.joining("\n"));
        String reply = model.query(Prompts.REVIEW, q.correctOption(), rules, q.code());
        Matcher difficulty = DIFFICULTY.matcher(reply);
        Matcher explanation = EXPLANATION.matcher(reply);
        Review review = new Review(
                difficulty.find() ? difficulty.group(1).toLowerCase() : "intermediate",
                explanation.find() ? explanation.group(1).strip() : reply.strip());
        LOG.info(() -> "[ACTION]   difficulty " + review.difficulty());
        return review;
    }

    /**
     * Small models happily explain a result the program never produced. An explanation that does
     * not even mention the real result is dropped, and the question keeps its plain verified key.
     */
    @Decision
    boolean consistent(QuestionFused event, Review review) {
        String correct = event.question().correctOption();
        String text = review.explanation().toLowerCase(Locale.ROOT);
        boolean ok;
        if (correct.equals("Compilation fails.")) {
            ok = text.contains("compil");
        } else if (SAYS_NO_COMPILE.matcher(text).find()) {
            ok = false;   // it compiles, whatever the model says
        } else if (correct.endsWith(" is thrown.")) {
            ok = text.contains(correct.replace(" is thrown.", "").toLowerCase(Locale.ROOT));
        } else {
            ok = correct.lines().map(String::strip).allMatch(line -> mentions(text, line.toLowerCase(Locale.ROOT)));
        }
        boolean consistent = ok;
        LOG.info(() -> "[DECISION] explanation mentions the real result: " + consistent);
        return consistent;
    }

    /** The printed line appears as a whole token: "4" is not found in "42" or "1.4". */
    private static boolean mentions(String text, String line) {
        return Pattern.compile("(?<![\\w.])" + Pattern.quote(line) + "(?![\\w]|\\.\\d)").matcher(text).find();
    }

    @Outcome
    void store(QuestionFused event, Review review) {
        Question reviewed = event.question().withReview(review.explanation(), review.difficulty());
        bank.put(reviewed);
        results.fused(reviewed.id(), reviewed);
        LOG.info(() -> "[OUTCOME]  " + reviewed.id() + " reviewed");
    }
}
