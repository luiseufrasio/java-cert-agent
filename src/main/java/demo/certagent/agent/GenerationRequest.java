package demo.certagent.agent;

/**
 * The CDI event that triggers the generator agent.
 *
 * @param id        correlates the agent's result with the HTTP request
 * @param section   the exam section
 * @param objective the exam objective the new question must test
 */
public record GenerationRequest(String id, String section, String objective) {
}
