package demo.certagent.agent;

import demo.certagent.Question;
import demo.certagent.QuestionBank;

import jakarta.ai.agent.Action;
import jakarta.ai.agent.Agent;
import jakarta.ai.agent.Decision;
import jakarta.ai.agent.LargeLanguageModel;
import jakarta.ai.agent.Outcome;
import jakarta.ai.agent.Result;
import jakarta.ai.agent.Trigger;
import jakarta.ai.agent.WorkflowScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Fuses two or three exam questions into a new, harder one, and verifies its answer key by
 * actually running the code.
 *
 * <pre>
 * &#64;Trigger   onRequest   a FusionRequest CDI event starts the workflow
 * &#64;Decision  canFuse     2 or 3 questions on different topics
 * &#64;Action    draft       the LLM writes the program and candidate answers   -> Draft
 * &#64;Action    run         tool call: compile and run the program            -> RunResult
 * &#64;Decision  usable      no endless program, no accidental compile error
 * &#64;Action    verify      the correct option is the real result             -> Question
 * &#64;Outcome   publish     save it and fire QuestionFused for the ReviewerAgent
 * </pre>
 *
 * Phases run in declaration order, and each one receives the earlier results by type.
 */
@Agent(name = "FusionAgent",
        description = "Fuses exam questions into a harder one whose answer is verified by running the code.")
@WorkflowScoped
public class FusionAgent {

    private static final Logger LOG = Logger.getLogger(FusionAgent.class.getName());

    @Inject
    LargeLanguageModel model;

    @Inject
    JavaRunner runner;

    @Inject
    QuestionBank bank;

    @Inject
    FusionResults results;

    @Inject
    Event<QuestionFused> fused;

    @Trigger
    void onRequest(FusionRequest request) {
        LOG.info(() -> "[TRIGGER]  fuse " + ids(request.sources()) + " into " + request.id());
    }

    @Decision
    Result canFuse(FusionRequest request) {
        List<Question> sources = request.sources();
        long topics = sources.stream().map(Question::topic).distinct().count();
        boolean ok = sources.size() >= 2 && sources.size() <= 3 && topics == sources.size();
        String reason = ok ? "ok" : "Pick 2 or 3 questions on different topics.";
        LOG.info(() -> "[DECISION] can fuse: " + ok);
        if (!ok) {
            results.rejected(request.id(), reason);
        }
        return new Result(ok, reason);
    }

    @Action
    Draft draft(FusionRequest request) {
        long start = System.currentTimeMillis();
        String reply = model.query(Prompts.FUSE, describe(request.sources()));
        Draft draft = Draft.parse(reply);
        LOG.info(() -> "[ACTION]   draft \"" + draft.topic() + "\" in " + since(start));
        return draft;
    }

    @Action
    RunResult run(Draft draft) {
        RunResult result = runner.run(draft.code());
        LOG.info(() -> "[ACTION]   tool call java Main.java -> " + result.kind() + ": "
                + (result.kind() == RunResult.Kind.COMPILE_ERROR ? result.detail() : result.asOption()));
        return result;
    }

    /**
     * A program that never ends cannot back an answer, and a compile error is only a fair trap when
     * one of the source questions was about compile errors. Otherwise the attempt is dropped and
     * the caller starts a fresh one.
     */
    @Decision
    boolean usable(FusionRequest request, RunResult result) {
        boolean compileTrapWanted = request.sources().stream()
                .anyMatch(q -> q.correctOption().equals("Compilation fails."));
        boolean usable = switch (result.kind()) {
            case OUTPUT, EXCEPTION -> true;
            case COMPILE_ERROR -> compileTrapWanted;
            case TIMEOUT -> false;
        };
        LOG.info(() -> "[DECISION] usable result: " + usable);
        return usable;
    }

    @Action
    Question verify(FusionRequest request, Draft draft, RunResult result) {
        List<String> options = AnswerKey.options(draft, result);
        int answer = options.indexOf(result.asOption());
        String guess = draft.modelAnswer() < 0 ? "(none)" : draft.options().get(draft.modelAnswer());
        LOG.info(() -> "[ACTION]   answer key from the real run: " + result.asOption().replace('\n', ' ')
                + "   (the model had said: " + guess.replace('\n', ' ') + ")");
        return new Question(request.id(), draft.topic(), draft.code(), options, answer,
                "Compiled and run on Java " + Runtime.version().feature() + ", it gives: " + result.asOption(),
                "?", ids(request.sources()), true);
    }

    @Outcome
    void publish(FusionRequest request, Question question) {
        bank.put(question);
        results.fused(request.id(), question);
        LOG.info(() -> "[OUTCOME]  " + question.id() + " published, handing it to the reviewer");
        fused.fire(new QuestionFused(question, request.sources()));
    }

    private static String describe(List<Question> sources) {
        return sources.stream()
                .map(q -> "Question \"" + q.topic() + "\"\n" + q.code() + "\nCorrect answer: " + q.correctOption()
                        + "\nWhy: " + q.explanation() + "\n")
                .collect(Collectors.joining("\n"));
    }

    private static List<String> ids(List<Question> questions) {
        return questions.stream().map(Question::id).toList();
    }

    private static String since(long start) {
        return (System.currentTimeMillis() - start) / 1000 + "s";
    }
}
