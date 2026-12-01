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
 * The agent's tool: compiles and runs a single-file program with the JDK that runs Payara
 * ({@code java Main.java}, the source-file launcher) and reports what really happened.
 *
 * <p>Demo-grade isolation only: a separate JVM, a small heap, a time limit and a throw-away
 * directory. Do not run model-written code like this on a shared server.
 */
@ApplicationScoped
public class JavaRunner {

    private static final long TIMEOUT_SECONDS = 10;
    private static final Pattern UNCAUGHT =
            Pattern.compile("Exception in thread \"main\" (?:[\\w$]+\\.)*([\\w$]+(?:Exception|Error))");

    public RunResult run(String code) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("java-cert-agent-");
            Files.writeString(dir.resolve("Main.java"), code);

            Path java = Path.of(System.getProperty("java.home"), "bin", "java");
            ProcessBuilder builder = new ProcessBuilder(java.toString(), "-Xmx64m", "Main.java")
                    .directory(dir.toFile());
            builder.environment().remove("JAVA_TOOL_OPTIONS");   // it prints a line on stderr
            Process process = builder.start();
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return new RunResult(RunResult.Kind.TIMEOUT, "");
            }
            String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            String err = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8).strip();

            if (err.contains("error: compilation failed")) {
                return new RunResult(RunResult.Kind.COMPILE_ERROR, err.lines().findFirst().orElse(""));
            }
            Matcher uncaught = UNCAUGHT.matcher(err);
            if (uncaught.find()) {
                return new RunResult(RunResult.Kind.EXCEPTION, uncaught.group(1));
            }
            return new RunResult(RunResult.Kind.OUTPUT, out.replace("\r\n", "\n"));
        } catch (IOException e) {
            throw new IllegalStateException("could not run the program", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        } finally {
            deleteQuietly(dir);
        }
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
