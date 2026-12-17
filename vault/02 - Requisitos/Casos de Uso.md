---
tipo: casos-de-uso
status: aceito
tags: [craftai, tipo/requisito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[MOC Requisitos]]", "[[Fluxos de Execução]]", "[[Mod de Exemplo]]"]
---

# Casos de Uso

Cenário de referência: a **máquina de processamento** do [[Mod de Exemplo]] (um "triturador" que transforma 1 minério em 2 pós, consome energia e leva 200 ticks por operação).

## UC-01 — Validar uma feature recém-implementada (exploratório)
**Ator:** agente. **Pré-condição:** spec de feature existe; código compila.
1. O agente lê a spec ([[Specs de Feature]]) e planeja a verificação.
2. Inicia ou reaproveita a instância persistente (RF-01, RF-05).
3. Monta a arena em lote: máquina, fonte de energia, baú de saída (RF-15).
4. Insere 1 minério via capability (RF-13), congela o tempo e avança 200 ticks (RF-19).
5. Inspeciona a saída (RF-12) e captura screenshot da máquina (RF-23).
6. Compara com a spec. Se passar → UC-02; se falhar → UC-04.

## UC-02 — Gerar um teste de regressão a partir da exploração
**Ator:** agente; **aprovador:** desenvolvedor.
1. O agente pede ao CraftAI o rascunho da sessão (RF-29).
2. O CraftAI devolve um cenário com os passos gravados e a arena (passos ou .nbt, RF-30).
3. O agente transforma observações em asserções tipadas e vincula às regras da spec (RF-28, RF-32).
4. O agente executa o rascunho em instância limpa e headless (RF-26).
5. O desenvolvedor revisa e aprova; o manifesto é atualizado (RF-31).

## UC-03 — Rodar a regressão em CI
**Ator:** CI. 1. Push/PR dispara a task Gradle (RF-33). 2. Servidor headless executa os cenários aprovados. 3. JUnit XML e resumo são publicados (RF-36). 4. Cenário aprovado alterado → execução marcada como "teste modificado".

## UC-04 — Diagnosticar uma falha
**Ator:** agente.
1. A execução falha numa asserção.
2. O CraftAI monta o pacote de evidências (RF-25): passo, esperado × obtido, snapshot da região, logs do intervalo, exceções, screenshot.
3. O agente formula hipóteses, corrige o código e reexecuta.
4. Após 3 falhas na mesma asserção, o agente para e entrega o diagnóstico ao desenvolvedor ([[Limites de Iteração e Escalonamento]]).

## UC-05 — Validar um problema visual
**Ator:** agente. 1. Coloca o bloco nos estados relevantes. 2. Consulta blockstate e modelo resolvido (introspecção). 3. Captura screenshots com câmera posicionada. 4. Avalia visualmente (exploração) e registra evidência. 5. Na F4, a cena vira golden image ([[Validação Visual]]).

## UC-06 — Instalar o CraftAI num mod existente
**Ator:** desenvolvedor. 1. Adiciona o plugin Gradle. 2. Registra o servidor MCP no agente (`claude mcp add ...`). 3. Instala as skills. 4. Pede ao agente o primeiro teste ([[Plugin Gradle]], [[Pacote de Skills para Agentes]]).
