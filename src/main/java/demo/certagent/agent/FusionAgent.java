package demo.certagent.agent;

import demo.certagent.Question;
import demo.certagent.QuestionBank;

import jakarta.ai.agent.Action;
import jakarta.ai.agent.Agent;
import jakarta.ai.agent.LargeLanguageModel;
import jakarta.ai.agent.Outcome;
import jakarta.ai.agent.Trigger;
import jakarta.ai.agent.WorkflowScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Step 1: the smallest useful agent. It asks the LLM to fuse two or three exam questions into a
 * new, harder one, and trusts the model's answer key.
 *
 * <pre>
 * &#64;Trigger   onRequest   a FusionRequest CDI event starts the workflow
 * &#64;Action    draft       the LLM writes the program, the options and the answer  -> Draft
 * &#64;Outcome   publish     save it
 * </pre>
 */
@Agent(name = "FusionAgent", description = "Fuses exam questions into a harder one.")
@WorkflowScoped
public class FusionAgent {

    private static final Logger LOG = Logger.getLogger(FusionAgent.class.getName());

    @Inject
    LargeLanguageModel model;

    @Inject
    QuestionBank bank;

    @Inject
    FusionResults results;

    @Trigger
    void onRequest(FusionRequest request) {
        LOG.info(() -> "[TRIGGER]  fuse " + ids(request.sources()) + " into " + request.id());
    }

    @Action
    Draft draft(FusionRequest request) {
        long start = System.currentTimeMillis();
        String reply = model.query(Prompts.FUSE, describe(request.sources()));
        Draft draft = Draft.parse(reply);
        LOG.info(() -> "[ACTION]   draft \"" + draft.topic() + "\" in " + since(start));
        return draft;
    }

    @Outcome
    void publish(FusionRequest request, Draft draft) {
        Question question = new Question(request.id(), draft.topic(), draft.code(), draft.options(),
                Math.max(0, draft.modelAnswer()), "Answer key written by the model.", "?",
                ids(request.sources()), false);
        bank.put(question);
        results.fused(request.id(), question);
        LOG.info(() -> "[OUTCOME]  " + question.id() + " published");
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
