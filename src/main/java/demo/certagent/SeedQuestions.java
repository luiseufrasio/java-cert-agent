package demo.certagent;

import java.util.List;

/**
 * Three hand-written questions. Every answer was checked by compiling and running the code on
 * Java 21.
 */
final class SeedQuestions {

    private SeedQuestions() {
    }

    private static final ExamTopics.Section OO = ExamTopics.SECTIONS.get(2);
    private static final ExamTopics.Section EXCEPTIONS = ExamTopics.SECTIONS.get(3);
    private static final ExamTopics.Section STREAMS = ExamTopics.SECTIONS.get(5);

    static final List<Question> ALL = List.of(
            new Question("s1", OO.name(), OO.objectives().get(4),
                    "Sealed shapes and guarded patterns",
                    """
                    A drawing app models its shapes with a sealed interface and records, and labels \
                    them with a pattern-matching `switch`. Note the guards (`when`) and the record \
                    pattern on `Rect`. What is the result of compiling and running `Main`?""",
                    """
                    import java.util.List;

                    sealed interface Shape permits Circle, Square, Rect {}
                    record Circle(double radius) implements Shape {}
                    record Square(int side) implements Shape {}
                    record Rect(int width, int height) implements Shape {}

                    public class Main {
                        static String label(Shape shape) {
                            return switch (shape) {
                                case Circle c when c.radius() > 1 -> "big circle";
                                case Circle c -> "circle";
                                case Rect(int w, int h) when w == h -> "square rect";
                                case Rect r -> "rect";
                                case Square s -> "square";
                            };
                        }

                        public static void main(String[] args) {
                            List<Shape> shapes = List.of(new Circle(1), new Rect(2, 2), new Square(3), new Circle(2.5));
                            System.out.println(shapes.stream().map(Main::label).toList());
                        }
                    }""",
                    List.of("[circle, square rect, square, big circle]",
                            "[big circle, square rect, square, big circle]",
                            "[circle, rect, square, big circle]",
                            "Compilation fails: the switch is not exhaustive without a default case."),
                    0,
                    List.of("Correct. Circle(1) fails the guard radius() > 1 (1 is not greater than 1), so it falls to "
                                    + "the unguarded `case Circle c`. Rect(2, 2) matches the record pattern and its guard "
                                    + "w == h. Square(3) and Circle(2.5) match their own cases.",
                            "Wrong. The guard is a strict comparison: a radius of exactly 1 is not > 1, so the first "
                                    + "circle is labelled \"circle\".",
                            "Wrong. Rect(2, 2) is deconstructed into w = 2 and h = 2, so the guard w == h is true and "
                                    + "the \"square rect\" case wins before the plain `case Rect r`.",
                            "Wrong. Shape is sealed and permits exactly Circle, Square and Rect. The unguarded cases "
                                    + "`Circle c`, `Rect r` and `Square s` cover every permitted type, so the switch is "
                                    + "exhaustive without a default."),
                    "seed"),

            new Question("s2", STREAMS.name(), STREAMS.objectives().get(1),
                    "Partitioning, grouping and minBy",
                    """
                    A library app summarizes its catalogue with collectors: it counts the books with \
                    more than 400 pages, and keeps one title per genre in a `TreeMap`. Look closely at \
                    what `minBy` compares. What is the output?""",
                    """
                    import java.util.*;
                    import java.util.stream.*;

                    public class Main {
                        record Book(String title, String genre, int pages) {}

                        public static void main(String[] args) {
                            List<Book> books = List.of(
                                    new Book("Dune", "sci-fi", 412),
                                    new Book("Emma", "classic", 474),
                                    new Book("Neuromancer", "sci-fi", 271),
                                    new Book("Ulysses", "classic", 730),
                                    new Book("Foundation", "sci-fi", 255));

                            Map<Boolean, Long> longBooks = books.stream()
                                    .collect(Collectors.partitioningBy(b -> b.pages() > 400, Collectors.counting()));

                            Map<String, Optional<String>> shortest = books.stream()
                                    .collect(Collectors.groupingBy(Book::genre, TreeMap::new,
                                            Collectors.mapping(Book::title, Collectors.minBy(Comparator.naturalOrder()))));

                            System.out.println(longBooks);
                            System.out.println(shortest);
                        }
                    }""",
                    List.of("{false=2, true=3}\n{classic=Optional[Emma], sci-fi=Optional[Dune]}",
                            "{false=2, true=3}\n{classic=Optional[Emma], sci-fi=Optional[Foundation]}",
                            "{true=3, false=2}\n{classic=Optional[Emma], sci-fi=Optional[Dune]}",
                            "{false=2, true=3}\n{classic=Emma, sci-fi=Dune}"),
                    0,
                    List.of("Correct. Dune, Emma and Ulysses have more than 400 pages, so true=3 and false=2; a "
                                    + "partitioning map always prints false first. mapping(Book::title, minBy(naturalOrder())) "
                                    + "compares the titles alphabetically, not the page counts, and TreeMap sorts the genres.",
                            "Wrong. The variable is called `shortest`, but minBy compares the mapped titles in natural "
                                    + "(alphabetical) order. \"Dune\" comes before \"Foundation\", even though Foundation has "
                                    + "fewer pages.",
                            "Wrong. The map returned by partitioningBy always has both keys and iterates false before true.",
                            "Wrong. minBy returns an Optional, because a group could be empty, so each value prints as "
                                    + "Optional[...]."),
                    "seed"),

            new Question("s3", EXCEPTIONS.name(), EXCEPTIONS.objectives().get(0),
                    "try-with-resources close order",
                    """
                    A service opens two resources with try-with-resources. The body throws, and every \
                    `close()` throws too. In which order do things happen, and how many exceptions does \
                    the catch block see as suppressed? What is the output?""",
                    """
                    public class Main {
                        static class Res implements AutoCloseable {
                            private final String name;

                            Res(String name) {
                                this.name = name;
                                System.out.print("open " + name + "; ");
                            }

                            @Override
                            public void close() {
                                System.out.print("close " + name + "; ");
                                throw new IllegalStateException(name);
                            }
                        }

                        public static void main(String[] args) {
                            try (Res a = new Res("A"); Res b = new Res("B")) {
                                System.out.print("body; ");
                                throw new RuntimeException("body");
                            } catch (RuntimeException e) {
                                System.out.print("caught " + e.getMessage() + ", suppressed " + e.getSuppressed().length + "; ");
                            } finally {
                                System.out.print("finally");
                            }
                        }
                    }""",
                    List.of("open A; open B; body; close B; close A; caught body, suppressed 2; finally",
                            "open A; open B; body; close A; close B; caught body, suppressed 2; finally",
                            "open A; open B; body; close B; close A; caught A, suppressed 0; finally",
                            "open A; open B; body; caught body, suppressed 0; close B; close A; finally"),
                    0,
                    List.of("Correct. Resources are closed in reverse order of declaration, before the catch block "
                                    + "runs. The body's exception is the primary one; the two exceptions thrown by close() "
                                    + "are added to it as suppressed exceptions.",
                            "Wrong. try-with-resources closes the resources in the reverse order they were opened: B, "
                                    + "then A.",
                            "Wrong. An exception from close() does not replace the one thrown by the body. The body's "
                                    + "exception stays primary and the close() exceptions are suppressed.",
                            "Wrong. The resources are closed when the try block ends, before the catch and finally "
                                    + "blocks run."),
                    "seed"));
}
