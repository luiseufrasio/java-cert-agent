# Java Cert Agent: Jakarta Agentic AI on Payara Micro

A small demo for the webinar *Build AI Agents the JAX-RS Way with Jakarta Agentic AI*.

This app was inspired by [java-cert](https://devchallenges.tech/java-cert), from devchallenges.tech.

The app is a tiny question bank for Oracle's **Java SE 21 Developer Professional** exam (1Z0-830),
with the look of the [java-cert](https://devchallenges.tech) study app: an explorer tree on the left,
grouped by the official exam sections, a blue (default) or dark theme, and the same CodeMirror Java
editor for the code. It starts with three hand-written
questions. You can add new ones in the editor, with the help of two agents:

- **QuestionGenerator** writes a draft for one of the official exam objectives.
- **QuestionReviewer** checks the draft before you save it. It **compiles and runs the code** to find
  out which option is really right (the JVM wins over the model), and writes an explanation for each
  option for you to edit.

```
 Browser ── POST /api/generations ──> JAX-RS ── fires GenerationRequest (CDI event)
                                                             │
   QuestionGenerator  @Trigger   onRequest                   ▼
                      @Action    write      the LLM writes statement, code, options   -> Draft
                      @Outcome   publish    ── fires ReviewRequest (CDI event)
                                                             │
 Browser ── POST /api/reviews ──────> JAX-RS ── fires ReviewRequest
                                                             │
   QuestionReviewer   @Trigger   onRequest                   ▼
                      @Decision  complete   a statement and 2+ options, or stop        (Result)
                      @Action    run        tool call: javac + java                    -> RunResult
                      @Action    match      which option states the real result        -> Evidence
                      @Action    explain    the LLM judges and explains each option    -> ModelReview
                      @Outcome   publish    the real result wins over the model        -> Review

 Browser ── POST /api/questions ────> saves the question you reviewed and edited
```

## Requirements

- JDK 21 (the demo was built on Azul Zulu 21) and Maven 3.9.
- [Ollama](https://ollama.com) with the model: `ollama pull gemma3:12b`. The smaller `gemma3:4b` also
  works (`--model gemma3:4b`), but it sometimes repeats an answer in several options.
- Payara Micro **7.2026.11**. The run script downloads it from Maven Central the first time. Payara
  Micro already contains the Jakarta Agentic AI runtime (`MICRO-INF/runtime/agentic-ai-core.jar`), so
  it needs no install step.

## Run it

There are two run scripts that do the same thing: `run.ps1` for Windows PowerShell and `run.sh` for
macOS and Linux.

```powershell
.\run.ps1                          # build, then run on http://localhost:8080/ with Ollama gemma3:12b
.\run.ps1 -Port 8090               # if 8080 is taken
```

```bash
./run.sh                           # build, then run on http://localhost:8080/ with Ollama gemma3:12b
./run.sh --port 8090               # if 8080 is taken
```

Without either script, these are the commands they run:

```bash
mvn dependency:get -Dartifact=fish.payara.extras:payara-micro:7.2026.11   # once
mvn clean package
java -jar ~/.m2/repository/fish/payara/extras/payara-micro/7.2026.11/payara-micro-7.2026.11.jar \
     --deploy target/java-cert-agent.war --contextroot / --port 8080 --nocluster
```

On a Mac, install the requirements with Homebrew if they are missing:
`brew install --cask zulu@21`, `brew install maven` and `brew install ollama` (or the Ollama app).
Check that `java -version` reports 21 before you start.

Open http://localhost:8080/, press **+ New question**, pick an exam objective and press **Generate
draft**. Watch the console: each phase logs a `[TRIGGER]`, `[DECISION]`, `[ACTION]` or `[OUTCOME]`
line. Two shortcuts help in a live demo: `/#new` opens the editor and `/?theme=dark` picks the dark theme.

## Same WAR, another model

The `LargeLanguageModel` that the agents inject is chosen by MicroProfile Config
(`META-INF/microprofile-config.properties`). Nothing in the code names a provider or a vendor SDK.

```powershell
$env:ANTHROPIC_API_KEY = '...'     # set it in your own terminal, never in the repo
.\run.ps1 -NoBuild -Llm claude     # profile "claude": provider anthropic, model claude-opus-5-5
.\run.ps1 -NoBuild -Model gemma3:4b
```

```bash
export ANTHROPIC_API_KEY=...       # set it in your own terminal, never in the repo
./run.sh --no-build --llm claude
./run.sh --no-build --model gemma3:4b
```

Without the scripts, add the property before `-jar`: `java -Dmp.config.profile=claude -jar ...`.

`-Llm claude` (`--llm claude`) only sets `mp.config.profile=claude`, which activates the `%claude.`
keys in the properties file. Any key can also be overridden on its own with a system property or an
environment variable such as `PAYARA_AGENTIC_LLM_PROVIDER`. Without an API key, the anthropic
provider fails at deployment with a clear message.

## The three steps

The git history has one tag per step of the live demo:

| Tag | What it adds |
|---|---|
| `step-1` | The app and one simple agent, `QuestionGenerator`: `@Trigger`, `@Action` (one LLM call), `@Outcome`. Its draft marks an answer, but nothing checks it. |
| `step-2` | A second agent, `QuestionReviewer`, behind the editor's **Ask the reviewer agent** button: a `@Decision`, a tool call that compiles and runs the code, and an LLM call that explains each option. |
| `step-3` | The agents work together: the generator's `@Outcome` fires a `ReviewRequest` CDI event, so every draft arrives already reviewed. |

```powershell
git checkout step-1; .\run.ps1     # on macOS: git checkout step-1 && ./run.sh
git diff step-2 step-3 -- src/main/java/demo/certagent/agent/QuestionGenerator.java
```

## API

| Method | Path | What it does |
|---|---|---|
| GET | `/api/questions` | all questions |
| POST | `/api/questions` | saves a question (400 with the problems if it is incomplete) |
| GET | `/api/topics` | the official 1Z0-830 sections and objectives |
| POST | `/api/generations` | `{"objective": "..."}`: a draft, plus its review from step 3 on |
| POST | `/api/reviews` | a question: the review (422 when the `@Decision` stops it) |
| GET | `/api/info` | the configured LLM and the JDK, shown in the header |

## Notes

- Jakarta Agentic AI is at **1.0.0-M1** (a milestone, not final). In M1 workflows are synchronous:
  `Event.fire` returns only after the whole workflow, LLM calls included, has finished. M1 has no
  MCP support.
- `@WorkflowScoped` is declared explicitly on the agents because `@Agent` is not a bean-defining
  annotation, so without `beans.xml` the class would not be discovered.
- Each workflow gets its own LLM conversation. A failed attempt (broken JSON or repeated options from a small model) is
  retried by the REST resource with a new event, so the retry does not inherit the failed turn.
- The reviewer uses `javac` and `java -cp . Main` instead of the single-file launcher: on Java 21 the
  launcher runs the first class in the file, and exam programs often declare records or interfaces
  before `Main`.
- `JavaRunner` runs the code in a separate JVM with a small heap, a 10 s limit and a temporary
  directory. That is fine for a local demo, not for a shared server.
- The run scripts build with `mvn clean package`, so switching tags never leaves classes of another
  step in the WAR.
- The exam objectives in `ExamTopics.java` are Oracle's wording from the 1Z0-830 exam page.
- The code field is CodeMirror 5, packed in the WAR as a WebJar (`org.webjars.npm:codemirror`), so
  the page loads nothing from a CDN and the demo runs offline with Ollama.
