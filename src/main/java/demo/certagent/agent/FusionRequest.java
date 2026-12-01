package demo.certagent.agent;

import demo.certagent.Question;

import java.util.List;

/**
 * CDI event that triggers one {@link FusionAgent} workflow.
 *
 * @param id      id the fused question will get
 * @param sources the questions to combine
 */
public record FusionRequest(String id, List<Question> sources) {
}
