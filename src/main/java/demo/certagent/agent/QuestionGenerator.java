package demo.certagent.agent;

import demo.certagent.Question;

import jakarta.ai.agent.Action;
import jakarta.ai.agent.Agent;
import jakarta.ai.agent.LargeLanguageModel;
import jakarta.ai.agent.Outcome;
import jakarta.ai.agent.Trigger;
import jakarta.ai.agent.WorkflowScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import java.util.logging.Logger;

/**
 * Writes a new question for one objective of the 1Z0-830 exam.
 *
 * <pre>
 * &#64;Trigger  onRequest  a GenerationRequest CDI event starts the workflow
 * &#64;Action   write      the LLM writes statement, code and options   -> Draft
 * &#64;Outcome  publish    hands the draft to the editor, and fires a ReviewRequest so the
 *                       QuestionReviewer agent checks it right away
 * </pre>
 */
@Agent(name = "QuestionGenerator",
        description = "Writes a new Java SE 21 exam question for one official exam objective.")
@WorkflowScoped
public class QuestionGenerator {

    private static final Logger LOG = Logger.getLogger(QuestionGenerator.class.getName());

    @Inject
    LargeLanguageModel model;

    @Inject
    AgentResults results;

    @Inject
    Event<ReviewRequest> review;

    @Trigger
    void onRequest(GenerationRequest request) {
        LOG.info(() -> "[TRIGGER]  generate a question on: " + request.objective());
    }

    @Action
    Draft write(GenerationRequest request) {
        long start = System.currentTimeMillis();
        Draft draft = Draft.parse(model.query(Prompts.GENERATE, request.section(), request.objective()));
        LOG.info(() -> "[ACTION]   the LLM wrote \"" + draft.title() + "\" in "
                + (System.currentTimeMillis() - start) + " ms");
        return draft;
    }

    @Outcome
    void publish(GenerationRequest request, Draft draft) {
        LOG.info(() -> "[OUTCOME]  draft ready, asking the QuestionReviewer agent");
        Question question = draft.toQuestion(request);
        results.put(request.id(), question);
        try {
            review.fire(new ReviewRequest(request.id(), question));   // a second agent, through a CDI event
        } catch (RuntimeException e) {
            LOG.warning(() -> "the review failed, the draft goes to the editor without it: " + e);
        }
    }
}
