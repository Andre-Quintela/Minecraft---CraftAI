---
tipo: epico
id: EP-14
fase: F2
prioridade: 14
status: backlog
tags: [craftai, tipo/epico, fase/f2]
criado: 2026-12-16
atualizado: 2026-12-17
---

# EP-14 — Regressão em CI e JUnit

## Requisitos cobertos
RF-25, RF-33, RF-36, RNF-02, RNF-12

## Decisões relacionadas
[[ADR-018 Formatos de Relatório]] · [[Regressão e CI]]

## Histórias
### HS-14.1 — Como CI, quero rodar a suíte com uma task Gradle
- [x] `craftaiTest` roda os aprovados em servidor headless efêmero e retorna código de saída correto.

### HS-14.2 — Como CI, quero JUnit XML e artefatos de evidência
- [x] JUnit XML válido; evidências e resumo em `run/craftai/runs/<id>/`. *(em `build/craftai/gametest/`: `junit.xml`, `report.html` e `scenarios/<id>.json`)*

### HS-14.3 — Como agente, quero o pacote de evidências completo em cada falha
- [ ] Conteúdo de [[Diagnóstico e Pacote de Evidências]] presente. *(passo, esperado × obtido, logs WARN+ do intervalo, blocos/NBT e entidades da arena, estado do menu; screenshot da arena no `scenario_run` em instância client; diff com a última execução verde pendente)*

### HS-14.4 — Como mantenedor, quero medir flaky
- [x] `--repeat N` reporta taxa de instabilidade por cenário; job de estabilidade documentado. *(`-Pcraftai.repeat=N`; `report.html` com tabela "Estabilidade" e aviso no log por cenário instável; `.github/workflows/stability.yml` semanal com 100 repetições)*

### HS-14.5 — Como desenvolvedor, quero reexecutar uma falha exatamente
- [x] `run.json` completo; `--replay <run-id>` reexecuta com os mesmos parâmetros. *(`build/craftai/runs/<run-id>/`: run.json com versões MC/NeoForge, commit git, seleção, repetição, propriedades JVM, arquivos e falhas + cópia dos cenários compilados, report.html e junit.xml; `-Pcraftai.replay=<run-id>` usa a cópia e os parâmetros; guarda as 20 últimas. Seed/regras de jogo: o mundo de GameTest é fixo, não há o que variar)*

## Dependências
[[EP-10 Formato de Cenário e Intérprete GameTest]] · [[EP-11 Asserções Tipadas]] · [[EP-13 Testes Aprovados e Specs de Feature]]
