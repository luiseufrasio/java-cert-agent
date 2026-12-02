package demo.certagent.agent;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where an agent's {@code @Outcome} leaves its result for the REST resource that fired the event.
 * In M1 {@code Event.fire} is synchronous, so the result is here as soon as {@code fire} returns.
 */
@ApplicationScoped
public class AgentResults {

    private final Map<String, Object> values = new ConcurrentHashMap<>();

    public void put(String id, Object value) {
        values.put(key(id, value.getClass()), value);
    }

    public <T> Optional<T> take(String id, Class<T> type) {
        return Optional.ofNullable(type.cast(values.remove(key(id, type))));
    }

    private static String key(String id, Class<?> type) {
        return id + "/" + type.getName();
    }
}
