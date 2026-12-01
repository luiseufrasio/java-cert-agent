package demo.certagent.agent;

import demo.certagent.Question;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the agents leave their result, so the REST call that fired the (synchronous) workflow can
 * read it back: either the fused question or the reason the workflow stopped.
 */
@ApplicationScoped
public class FusionResults {

    public sealed interface Result permits Fused, Rejected {
    }

    public record Fused(Question question) implements Result {
    }

    public record Rejected(String reason) implements Result {
    }

    private final Map<String, Result> results = new ConcurrentHashMap<>();

    public void fused(String requestId, Question question) {
        results.put(requestId, new Fused(question));
    }

    public void rejected(String requestId, String reason) {
        results.put(requestId, new Rejected(reason));
    }

    public Result take(String requestId) {
        return results.remove(requestId);
    }
}
