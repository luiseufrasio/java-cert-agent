package demo.certagent.agent;

import jakarta.enterprise.context.ApplicationScoped;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The reviewer agent's tool: compiles and runs a program with the JDK that runs Payara, and reports
 * what really happened.
 *
 * <p>It uses {@code javac} and then {@code java -cp . Main}, not the single-file launcher: on Java 21
 * the launcher runs the first class in the file, and exam programs often declare records or
 * interfaces before {@code Main}.
 *
 * <p>Demo-grade isolation only: a separate JVM, a small heap, a time limit and a throw-away
 * directory. Do not run untrusted code like this on a shared server.
 */
@ApplicationScoped
public class JavaRunner {

    private static final long TIMEOUT_SECONDS = 10;
    private static final Pattern UNCAUGHT =
            Pattern.compile("Exception in thread \"main\" (?:[\\w$]+\\.)*([\\w$]+(?:Exception|Error))");
    private static final Pattern MAIN_CLASS = Pattern.compile("public\\s+(?:final\\s+)?class\\s+Main\\b");
    private static final Pattern MAIN_METHOD = Pattern.compile("static\\s+void\\s+main\\s*\\(");

    /** True when the code is a complete program: a public class Main with a main method. */
    public boolean runnable(String code) {
        return code != null && MAIN_CLASS.matcher(code).find() && MAIN_METHOD.matcher(code).find();
    }

    public RunResult run(String code) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("java-cert-agent-");
            Files.writeString(dir.resolve("Main.java"), code);
            Path bin = Path.of(System.getProperty("java.home"), "bin");

            Process javac = start(dir, bin.resolve("javac").toString(), "-nowarn", "-encoding", "UTF-8", "Main.java");
            if (!javac.waitFor(30, TimeUnit.SECONDS)) {
                javac.destroyForcibly();
                throw new IllegalStateException("javac did not finish");
            }
            if (javac.exitValue() != 0) {
                String errors = read(javac.getInputStream()) + "\n" + read(javac.getErrorStream());
                String first = errors.lines().filter(l -> l.contains("error:")).findFirst().orElse("compilation failed");
                return new RunResult(RunResult.Kind.COMPILE_ERROR, first.replaceFirst("^.*?error:\\s*", ""));
            }

            Process java = start(dir, bin.resolve("java").toString(), "-Xmx64m", "-cp", ".", "Main");
            if (!java.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                java.destroyForcibly();
                return new RunResult(RunResult.Kind.TIMEOUT, "");
            }
            String out = read(java.getInputStream());
            Matcher uncaught = UNCAUGHT.matcher(read(java.getErrorStream()));
            if (uncaught.find()) {
                return new RunResult(RunResult.Kind.EXCEPTION, uncaught.group(1));
            }
            return new RunResult(RunResult.Kind.OUTPUT, out);
        } catch (IOException e) {
            throw new IllegalStateException("could not run the program", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        } finally {
            deleteQuietly(dir);
        }
    }

    private static Process start(Path dir, String... command) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(dir.toFile());
        builder.environment().remove("JAVA_TOOL_OPTIONS");   // it prints a line on stderr
        return builder.start();
    }

    private static String read(java.io.InputStream in) throws IOException {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").strip();
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) return;
        try (var files = Files.walk(dir)) {
            files.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // temp directory, the OS cleans it up eventually
        }
    }
}
