package demo.certagent.agent;

import demo.certagent.Question;

import java.util.List;

/**
 * CDI event fired by {@link FusionAgent}; it triggers the {@link ReviewerAgent}.
 *
 * @param question the fused question, answer key already verified
 * @param sources  the questions it was fused from, whose explanations name the rules involved
 */
public record QuestionFused(Question question, List<Question> sources) {
}
