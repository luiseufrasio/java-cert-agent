# Java Cert Agent: Jakarta Agentic AI on Payara Micro

A small demo for the webinar *Build AI Agents the JAX-RS Way with Jakarta Agentic AI*.

This app was inspired by [java-cert](https://devchallenges.tech/java-cert), from devchallenges.tech.

The app starts with seven hand-written Java OCP 21 trick questions. Pick two or three of them, and an
agent fuses them into a new, harder question that combines all of their traps. The model writes the
question, but the **answer key comes from compiling and running the code**, never from the model.
A second agent then explains the result and rates the difficulty.

```
 Browser ── POST /api/fusions ──> JAX-RS resource ── fires FusionRequest (CDI event)
                                                             │
   FusionAgent  @Trigger   onRequest                        ▼
                @Decision  canFuse     2 or 3 questions, different topics
                @Action    draft       LLM writes program + options
                @Action    run         tool call: java Main.java
                @Decision  usable      no endless program, no accidental compile error
                @Action    verify      correct option = the real output
                @Outcome   publish     ── fires QuestionFused (CDI event)
                                                             │
   ReviewerAgent @Trigger  onFused                           ▼
                 @Action   review      LLM explains and rates difficulty
                 @Decision consistent  the explanation must mention the real result
                 @Outcome  store
```

## Requirements

- JDK 21 (the demo was built on Azul Zulu 21) and Maven 3.9.
- [Ollama](https://ollama.com) with the small model: `ollama pull gemma3:4b`.
- Payara Micro **7.2026.11**. The run script downloads it from Maven Central the first time. Payara
  Micro already contains the Jakarta Agentic AI runtime (`MICRO-INF/runtime/agentic-ai-core.jar`), so
  it needs no install step.

## Run it

There are two run scripts that do the same thing: `run.ps1` for Windows PowerShell and `run.sh` for
macOS and Linux.

```powershell
.\run.ps1                          # build, then run on http://localhost:8080/ with Ollama gemma3:4b
.\run.ps1 -Port 8090               # if 8080 is taken
```

```bash
./run.sh                           # build, then run on http://localhost:8080/ with Ollama gemma3:4b
./run.sh --port 8090               # if 8080 is taken
```

Without either script, these are the commands they run:

```bash
mvn dependency:get -Dartifact=fish.payara.extras:payara-micro:7.2026.11   # once
mvn package
java -jar ~/.m2/repository/fish/payara/extras/payara-micro/7.2026.11/payara-micro-7.2026.11.jar \
     --deploy target/java-cert-agent.war --contextroot / --port 8080 --nocluster
```

On a Mac, install the requirements with Homebrew if they are missing:
`brew install --cask zulu@21`, `brew install maven` and `brew install ollama` (or the Ollama app).
Check that `java -version` reports 21 before you start.

Open http://localhost:8080/, tick two or three questions and press **Fuse selected**. Watch the
console: each phase logs a `[TRIGGER]`, `[DECISION]`, `[ACTION]` or `[OUTCOME]` line, and the
`verify` step prints the answer the model *believed* next to the one the JVM produced.

## Same WAR, another model

The `LargeLanguageModel` that the agents inject is chosen by MicroProfile Config
(`META-INF/microprofile-config.properties`). Nothing in the code names a provider or a vendor SDK.

```powershell
$env:ANTHROPIC_API_KEY = '...'     # set it in your own terminal, never in the repo
.\run.ps1 -NoBuild -Llm claude     # profile "claude": provider anthropic, model claude-opus-5-5
.\run.ps1 -NoBuild -Model gemma3:12b
```

```bash
export ANTHROPIC_API_KEY=...       # set it in your own terminal, never in the repo
./run.sh --no-build --llm claude
./run.sh --no-build --model gemma3:12b
```

Without the scripts, add the property before `-jar`: `java -Dmp.config.profile=claude -jar ...`.

`-Llm claude` (`--llm claude`) only sets `mp.config.profile=claude`, which activates the `%claude.` keys in the
properties file. Any key can also be overridden on its own with a system property or an environment
variable such as `PAYARA_AGENTIC_LLM_PROVIDER`. Without an API key, the anthropic provider fails at
deployment with a clear message.

## The three steps

The git history has one tag per step of the live demo:

| Tag | What it adds |
|---|---|
| `step-1` | One agent: `@Trigger`, `@Action` (LLM call), `@Outcome`. It trusts the model's answer key, which is often wrong. |
| `step-2` | `@Decision` steps and a tool call: the code is compiled and run, and the real result becomes the answer key. |
| `step-3` | A second agent, `ReviewerAgent`, triggered by a CDI event fired from the first agent's `@Outcome`. |

```powershell
git checkout step-1; .\run.ps1     # on macOS: git checkout step-1 && ./run.sh
git diff step-1 step-2 -- src/main/java/demo/certagent/agent/FusionAgent.java
```

## Notes

- Jakarta Agentic AI is at **1.0.0-M1** (a milestone, not final). In M1 workflows are synchronous:
  `Event.fire` returns only after the whole workflow, LLM calls included, has finished. M1 has no
  MCP support.
- `@WorkflowScoped` is declared explicitly on the agents because `@Agent` is not a bean-defining
  annotation, so without `beans.xml` the class would not be discovered.
- Each workflow gets its own LLM conversation. A failed attempt (broken JSON, an endless program) is
  retried by the REST resource with a new event, so the retry does not inherit the failed turn.
- `JavaRunner` runs model-written code in a separate JVM with a small heap, a 10 s limit and a
  temporary directory. That is fine for a local demo, not for a shared server.
