# Roteiro da demo — Azul webinar, 03/12/2026, 12:00 (BRT)

Sessão de 50 min. Sua parte: **25–30 min** de demo ao vivo. O roteiro abaixo fecha em ~25 min e
deixa folga. Cada etapa tem uma tag no git: se algo travar, `git checkout step-N` e siga.

## Antes de entrar no ar (30 min antes)

> **No MacBook**, troque os comandos do PowerShell pelos do `run.sh`: `.\run.ps1` → `./run.sh`,
> `-Port 8090` → `--port 8090`, `-NoBuild -Llm claude` → `--no-build --llm claude` e
> `$env:ANTHROPIC_API_KEY = '...'` → `export ANTHROPIC_API_KEY=...`. Rode `git checkout` com `&&`
> no lugar do `;`.

1. **Porta 8080 livre.** O seu Payara local (domain) estava usando a 8080. Pare o domínio ou use
   `-Port 8090` em todos os comandos.
2. **Modelo quente na GPU:** `ollama run gemma3:4b "hi"`. A primeira chamada carrega o modelo e
   demora. Depois disso cada fusão leva de 4 a 6 s na sua RTX 3070 Ti.
3. **Payara Micro no cache:** rode `.\run.ps1` uma vez. Ele baixa o 7.2026.11 do Maven Central.
4. **Chave da Anthropic** num terminal fora da tela: `$env:ANTHROPIC_API_KEY = '...'`. É nesse
   terminal que você vai rodar o passo 4. Nunca mostre a chave na tela.
5. `git checkout step-1`, fonte grande no IDE e no terminal, navegador em http://localhost:8080/.
6. Tenha à mão: `git diff step-1 step-2 -- src/main/java/demo/certagent/agent/FusionAgent.java`.

## 0. Abertura (2 min)

- Mostre a página: 7 pegadinhas da prova OCP 21 (cache de `Integer`, ternário, `List.remove`...).
- A ideia: escolher 2 ou 3 questões e pedir para um agente **fundir** tudo numa questão mais difícil.
- Cabeçalho: **LLM ollama · gemma3:4b** e **JDK Azul Zulu 21**. Tudo local, sem custo de API.

## 1. Um agente mínimo — tag `step-1` (5 min)

Abra `FusionAgent.java`:
- É um bean CDI com `@Agent` e `@WorkflowScoped`.
- `@Trigger onRequest(FusionRequest)`: o agente é disparado por um **evento CDI**.
- `@Action draft`: uma linha, `model.query(Prompts.FUSE, ...)`. O `LargeLanguageModel` é injetado.
- `@Outcome publish`: grava a questão.

Abra também `QuestionResource.fuse`: `trigger.fire(...)` é **síncrono** no M1, então a resposta HTTP
já sai com a questão pronta. Mostre `microprofile-config.properties`: provider `ollama`, modelo
`gemma3:4b`.

**Demo:** funda **q4 + q6** e responda a questão. No teste, o modelo errou o próprio gabarito nas 3
fusões: em uma ele marcou `[30]` como resposta de um programa que nem compila.
> "O modelo escreve bem, mas não dá para confiar no gabarito dele. Vamos dar uma ferramenta ao agente."

## 2. `@Decision` e uma chamada de ferramenta — tag `step-2` (8 min)

Mostre o diff (ou digite, se der tempo):
- `@Decision canFuse`: retorna `Result(false, motivo)` para menos de 2 ou mais de 3 questões. O
  workflow para ali, e as ações seguintes nem rodam. **Demo rápida:** marque 4 questões e clique em
  Fuse. A página não bloqueia: quem recusa é o agente, e a mensagem do `Result` aparece na barra.
- `@Action run`: a ferramenta. `JavaRunner` executa `java Main.java` (source launcher do JDK 21)
  num processo separado, com limite de 10 s.
- `@Decision usable`: descarta programa que não termina e erro de compilação acidental.
- `@Action verify`: a opção correta passa a ser **a saída real**. As respostas do modelo viram
  distratores.
- Fale da passagem de dados **por tipo**: `verify(FusionRequest, Draft, RunResult)` recebe os
  resultados das fases anteriores sem nenhuma ligação manual.

**Demo:** funda q1 + q5. No log aparece:
`answer key from the real run: ... (the model had said: ...)`. O selo verde na página diz
"answer key from really running the code".

## 3. Segundo agente via evento CDI — tag `step-3` (5 min)

- `FusionAgent.publish` agora faz `fused.fire(new QuestionFused(...))`: uma linha a mais.
- `ReviewerAgent`: outro `@Agent`, com `@Trigger onFused(QuestionFused)`. Ele roda em outro
  workflow, com conversa nova com o LLM.
- `@Action review`: explicação e dificuldade.
- `@Decision consistent`: se a explicação não menciona o resultado real, ela é descartada. Nos
  testes com o gemma3:4b, umas 3 de cada 5 explicações contradiziam o resultado: o modelo pequeno
  explica com confiança uma saída que o programa nunca produziu.

**Demo:** funda q3 + q4 e mostre no log os dois agentes encadeados (`[TRIGGER] review f1`).

## 4. Trocar de modelo sem recompilar (4 min)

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
- **Demo:** funda as mesmas q3 + q4. Compare a fusão (as armadilhas costumam interagir de verdade) e
  a explicação, que agora passa no `@Decision consistent`.

## 5. Passo de instalação e status da especificação (3 min)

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
| Ollama lento ou travado | `ollama ps`. Se o modelo não estiver carregado, `ollama run gemma3:4b "hi"` |
| Modelo devolve JSON quebrado | O resource já tenta 3 vezes; clique de novo |
| Anthropic falha (rede, chave) | Fique no Ollama e mostre só o `microprofile-config.properties` e o comando |
| Porta 8080 ocupada | `.\run.ps1 -Port 8090` |
| Código digitado ao vivo não compila | `git stash; git checkout step-N` |

## Pendências do ticket

- [ ] Confirmar que o M1 ainda é o milestone mais recente.
- [ ] Testar o passo 4 com a sua chave (eu não tenho e nem devo usar a sua).
- [ ] Combinar com o Luqman a divisão do tempo (25–30 min para a demo).
