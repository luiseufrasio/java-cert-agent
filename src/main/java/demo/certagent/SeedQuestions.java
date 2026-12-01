package demo.certagent;

import java.util.List;

/** The hand-written questions the demo starts with. Each answer was checked by running the code. */
final class SeedQuestions {

    private SeedQuestions() {
    }

    static final List<Question> ALL = List.of(
            seed("q1", "Wrapper caching", """
                    public class Main {
                        public static void main(String[] args) {
                            Integer a = 127, b = 127;
                            Integer c = 128, d = 128;
                            System.out.println((a == b) + " " + (c == d));
                        }
                    }""",
                    List.of("true true", "true false", "false false", "false true"), 1,
                    "Integer.valueOf caches -128..127, so a and b are the same object. 128 is outside the "
                            + "cache, so c and d are two different objects and == compares references."),

            seed("q2", "String immutability", """
                    public class Main {
                        public static void main(String[] args) {
                            String s = "java";
                            s.concat("21");
                            s.toUpperCase();
                            System.out.println(s + s.length());
                        }
                    }""",
                    List.of("JAVA216", "java216", "java4", "JAVA4"), 2,
                    "Strings are immutable: concat and toUpperCase return new strings that are thrown away, "
                            + "so s is still \"java\"."),

            seed("q3", "List.remove(int) vs remove(Object)", """
                    import java.util.*;

                    public class Main {
                        public static void main(String[] args) {
                            List<Integer> list = new ArrayList<>(List.of(10, 20, 30));
                            list.remove(1);
                            list.remove(Integer.valueOf(10));
                            System.out.println(list);
                        }
                    }""",
                    List.of("[20, 30]", "[30]", "[10, 30]", "IndexOutOfBoundsException is thrown."), 1,
                    "remove(1) picks the remove(int index) overload and removes 20. "
                            + "remove(Integer.valueOf(10)) picks remove(Object) and removes 10."),

            seed("q4", "return in try/finally", """
                    public class Main {
                        static int value() {
                            int x = 1;
                            try {
                                return x;
                            } finally {
                                x = 2;
                            }
                        }

                        public static void main(String[] args) {
                            System.out.println(value());
                        }
                    }""",
                    List.of("1", "2", "Compilation fails.", "0"), 0,
                    "The return value is evaluated before finally runs. Changing x in finally does not change "
                            + "the value already returned (a return inside finally would)."),

            seed("q5", "Ternary numeric promotion", """
                    public class Main {
                        public static void main(String[] args) {
                            Object o = true ? 1 : 2.0;
                            System.out.println(o);
                        }
                    }""",
                    List.of("1", "1.0", "2.0", "Compilation fails."), 1,
                    "When the two operands of ?: are numeric, binary numeric promotion applies: the int 1 "
                            + "is widened to double, then boxed to Double."),

            seed("q6", "switch fall-through", """
                    public class Main {
                        public static void main(String[] args) {
                            int day = 2;
                            String result = "";
                            switch (day) {
                                case 1: result += "one ";
                                case 2: result += "two ";
                                case 3: result += "three ";
                                default: result += "other";
                            }
                            System.out.println(result);
                        }
                    }""",
                    List.of("two", "two three other", "two other", "one two three other"), 1,
                    "Without break, a classic switch falls through: execution starts at case 2 and runs "
                            + "every statement below it, including default."),

            seed("q7", "Lambdas and effectively final", """
                    public class Main {
                        public static void main(String[] args) {
                            int count = 0;
                            Runnable r = () -> System.out.println(count);
                            count++;
                            r.run();
                        }
                    }""",
                    List.of("0", "1", "Compilation fails.", "Nothing is printed."), 2,
                    "A lambda can only use local variables that are final or effectively final. "
                            + "count++ makes count not effectively final, so the lambda does not compile."));

    private static Question seed(String id, String topic, String code, List<String> options, int answer,
                                 String explanation) {
        return new Question(id, topic, code, options, answer, explanation, "basic", List.of(), true);
    }
}
