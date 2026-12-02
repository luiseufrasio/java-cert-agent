package demo.certagent;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** In-memory question bank: three seed questions plus the ones saved in the app. */
@ApplicationScoped
public class QuestionBank {

    private final List<Question> questions = new ArrayList<>(SeedQuestions.ALL);
    private final AtomicInteger saved = new AtomicInteger();

    public synchronized List<Question> all() {
        return List.copyOf(questions);
    }

    /** Saves a new question and returns it with its id. */
    public synchronized Question save(Question question) {
        Question withId = question.withId("n" + saved.incrementAndGet());
        questions.add(withId);
        return withId;
    }
}
