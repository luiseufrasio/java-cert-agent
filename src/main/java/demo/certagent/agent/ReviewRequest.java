package demo.certagent.agent;

import demo.certagent.Question;

/**
 * The CDI event that triggers the reviewer agent.
 *
 * @param id       correlates the agent's result with the HTTP request
 * @param question the question as it is in the editor, not saved yet
 */
public record ReviewRequest(String id, Question question) {
}
