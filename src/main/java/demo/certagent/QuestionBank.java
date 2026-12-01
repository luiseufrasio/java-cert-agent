package demo.certagent;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** In-memory question bank: a few hand-written OCP-style traps plus everything the agents fuse. */
@ApplicationScoped
public class QuestionBank {

    private final Map<String, Question> questions = new ConcurrentHashMap<>();
    private final List<String> order = new ArrayList<>();
    private final AtomicInteger fusedCount = new AtomicInteger();

    public QuestionBank() {
        SeedQuestions.ALL.forEach(this::put);
    }

    public synchronized List<Question> all() {
        return order.stream().map(questions::get).toList();
    }

    public Optional<Question> find(String id) {
        return Optional.ofNullable(questions.get(id));
    }

    public String nextFusedId() {
        return "f" + fusedCount.incrementAndGet();
    }

    /** Adds a question, or replaces the one with the same id (e.g. after the review). */
    public synchronized void put(Question question) {
        if (questions.put(question.id(), question) == null) {
            order.add(question.id());
        }
    }
}
