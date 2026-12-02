# Roteiro da demo — Azul webinar, 03/12/2026, 12:00 (BRT)

Sessão de 50 min. Sua parte: **25–30 min** de demo ao vivo. O roteiro abaixo fecha em ~26 min e
deixa folga. Cada etapa tem uma tag no git: se algo travar, `git checkout step-N` e siga.

## Antes de entrar no ar (30 min antes)

> **No MacBook**, troque os comandos do PowerShell pelos do `run.sh`: `.\run.ps1` → `./run.sh`,
> `-Port 8090` → `--port 8090`, `-NoBuild -Llm claude` → `--no-build --llm claude` e
> `$env:ANTHROPIC_API_KEY = '...'` → `export ANTHROPIC_API_KEY=...`. Rode `git checkout` com `&&`
> no lugar do `;`.

1. **Porta 8080 livre.** O seu Payara local (domain) estava usando a 8080. Pare o domínio ou use
   `-Port 8090` em todos os comandos.
2. **Modelo quente:** `ollama run gemma3:12b "hi"`. A primeira chamada carrega o modelo e demora.
   Depois disso, na sua RTX 3070 Ti, gerar leva de 2 a 5 s e revisar de 3 a 5 s. No MacBook, meça
   antes.
3. **Payara Micro no cache:** rode o script uma vez. Ele baixa o 7.2026.11 do Maven Central.
4. **Chave da Anthropic** num terminal fora da tela: `$env:ANTHROPIC_API_KEY = '...'`. É nesse
   terminal que você vai rodar o passo 4. Nunca mostre a chave na tela.
5. `git checkout step-1`, fonte grande no IDE e no terminal, navegador em http://localhost:8080/
   (o tema blue é o padrão; `?theme=dark` abre o dark dourado. Use o que ficar melhor no
   compartilhamento de tela).
6. Tenha à mão: `git diff step-2 step-3 -- src/main/java/demo/certagent/agent/QuestionGenerator.java`.

## 0. Abertura (2 min)

- Mostre a página: a árvore à esquerda segue as **seções oficiais do exame 1Z0-830**. São só 3
  questões escritas à mão, com enunciado e explicação por alternativa.
- Abra uma (ex.: *try-with-resources close order*), escolha uma alternativa e clique em **Reveal
  answer**: cada alternativa mostra por que está certa ou errada.
- O problema: escrever questões boas dá trabalho. Vamos pôr agentes para ajudar, sem confiar cegamente
  neles.
- Cabeçalho: **LLM ollama · gemma3:12b** e **JDK Azul Zulu 21**. Tudo local, sem custo de API.

## 1. Um agente simples — tag `step-1` (5 min)

Abra `QuestionGenerator.java`:
- É um bean CDI com `@Agent` e `@WorkflowScoped`.
- `@Trigger onRequest(GenerationRequest)`: o agente é disparado por um **evento CDI**.
- `@Action write`: uma linha, `model.query(Prompts.GENERATE, section, objective)`. O
  `LargeLanguageModel` é injetado. Mostre o prompt em `Prompts.java`.
- `@Outcome publish`: entrega o rascunho para o editor.

Abra `GenerationResource.generate`: `trigger.fire(...)` é **síncrono** no M1, então a resposta HTTP já
sai com o rascunho. Mostre `microprofile-config.properties`: provider `ollama`, modelo `gemma3:12b`.
Mostre também `ExamTopics.java`: os objetivos são o texto oficial da Oracle.

**Demo:** **+ New question**, escolha um objetivo (ex.: *Create Java arrays, List, Set, Map, and
Deque...*) e clique em **Generate draft**. O formulário se preenche, com uma alternativa marcada pelo
modelo.
> "Está bonito. Mas a alternativa que o modelo marcou está certa? Ninguém conferiu."

Clique em **Ask the reviewer agent**: a página avisa que ainda não há revisor nesta etapa.

## 2. O agente revisor — tag `step-2` (9 min)

Abra `QuestionReviewer.java` e percorra as fases na ordem:
- `@Decision complete`: retorna `Result(false, ...)` se não houver enunciado ou duas alternativas. O
  workflow para ali, e as ações seguintes nem rodam.
- `@Action run`: **a ferramenta**. `JavaRunner` compila com `javac` e roda com `java` num processo
  separado, com limite de 10 s.
- `@Action match`: qual alternativa diz exatamente o que a JVM fez → `Evidence`.
- `@Action explain`: o LLM recebe a questão **e os fatos da execução**, julga e escreve uma explicação
  por alternativa.
- `@Outcome publish`: **a JVM ganha do modelo**. Se a execução decide, a opinião do modelo é ignorada.
- Fale da passagem de dados **por tipo**: `publish(ReviewRequest, Evidence, ModelReview)` recebe os
  resultados das fases anteriores sem nenhuma ligação manual.

**Demo:**
1. Clique em **Ask the reviewer agent** com o formulário vazio: aparece "Write the statement and at
   least two options first." É o `@Decision` barrando.
2. Gere um rascunho e peça a revisão. No log aparecem as fases (`ran the code on Java 21: ...`,
   `option that states the real result: ...`). Na página: o veredito, o resultado real e as
   explicações destacadas em cada alternativa.
3. Se o modelo tiver acertado, **marque de propósito uma alternativa errada** e peça a revisão de
   novo: "The marked answer (B) looks wrong", com o botão **Mark A as correct**.
> No teste, o gerador marcou "Monitor" e a JVM imprimiu "Laptop". Modelos pequenos como o gemma3:4b também escrevem código
> que não compila (ex.: `public enum` fora da `Main`); o revisor mostra "Compilation fails (...)".

## 3. Dois agentes juntos via evento CDI — tag `step-3` (5 min)

- Mostre o diff do `QuestionGenerator`: o `@Outcome` agora faz `review.fire(new ReviewRequest(...))`.
  Uma linha (mais o `@Inject Event<ReviewRequest>`).
- O revisor não mudou nada: ele reage ao mesmo evento, venha do botão ou do outro agente.

**Demo:** gere um rascunho. A mensagem diz "Draft written and reviewed by the second agent in Xs", e
o painel de revisão já aparece. No log, os dois agentes encadeados (`[OUTCOME] draft ready, asking the
QuestionReviewer agent` → `[TRIGGER] review ...`). Corrija o que for preciso, edite as explicações e
clique em **Save question**: ela entra na árvore com a etiqueta **AI**. Abra e clique em **Reveal
answer**.

## 4. Trocar de modelo sem recompilar (3 min)

No terminal com a chave já configurada:
```powershell
.\run.ps1 -NoBuild -Llm claude
```
- O cabeçalho muda para **anthropic · claude-opus-5-5**. É o mesmo WAR: nenhuma linha de código e
  nenhum SDK de fornecedor mudou.
- `-Llm claude` só define `mp.config.profile=claude`. O arquivo tem as chaves `%claude.` com o provider
  e o modelo. Se a Azul ou a Payara preferirem "uma propriedade só, `payara.agentic.llm.provider`",
  use `-Provider anthropic -Model claude-opus-5-5` (são duas propriedades, porque o modelo padrão do
  Payara para a Anthropic é outro).
- **Demo:** gere uma questão para o mesmo objetivo e compare com a do gemma3:12b.

## 5. Passo de instalação e status da especificação (2 min)

- **Payara Micro:** o runtime Agentic AI já vem dentro do jar (`MICRO-INF/runtime/agentic-ai-core.jar`).
  Não há passo manual.
- **Payara Server:** é ali que vale o passo do ticket: copiar `agentic-ai-core.jar` para
  `glassfish/modules/` e limpar o cache OSGi (`domains/domain1/osgi-cache`) antes de subir o domínio.
  Mostre em slide ou no terminal; não dá tempo de reinstalar ao vivo.
- **Status:** a especificação está no 1.0.0-M1 (30/07/2026), um rascunho para feedback.
  - Fica fora da plataforma Jakarta EE por enquanto.
  - No M1 os workflows são **síncronos** e **não há suporte a MCP**. Não apresente MCP como recurso.

## Plano B

| Problema | O que fazer |
|---|---|
| Ollama lento ou travado | `ollama ps`. Se o modelo não estiver carregado, `ollama run gemma3:12b "hi"` |
| Modelo devolve JSON quebrado | O resource já tenta 3 vezes; se vier erro, clique de novo |
| O rascunho veio sem graça | Gere de novo ou troque o objetivo; o ponto da demo é a revisão |
| Anthropic falha (rede, chave) | Fique no Ollama e mostre só o `microprofile-config.properties` e o comando |
| Porta 8080 ocupada | `.\run.ps1 -Port 8090` |
| Código digitado ao vivo não compila | `git stash; git checkout step-N` |

## Pendências do ticket

- [ ] Confirmar que o M1 ainda é o milestone mais recente.
- [ ] Testar o passo 4 com a sua chave (eu não tenho e nem devo usar a sua).
- [ ] Combinar com o Luqman a divisão do tempo (25–30 min para a demo).
- [ ] Ensaiar no MacBook e medir os tempos de geração e revisão.
