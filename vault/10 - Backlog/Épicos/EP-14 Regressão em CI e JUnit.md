---
tipo: epico
id: EP-14
fase: F2
prioridade: 14
status: backlog
tags: [craftai, tipo/epico, fase/f2]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-14 — Regressão em CI e JUnit

## Requisitos cobertos
RF-25, RF-33, RF-36, RNF-02, RNF-12

## Decisões relacionadas
[[ADR-018 Formatos de Relatório]] · [[Regressão e CI]]

## Histórias
### HS-14.1 — Como CI, quero rodar a suíte com uma task Gradle
- [ ] `craftaiTest` roda os aprovados em servidor headless efêmero e retorna código de saída correto.

### HS-14.2 — Como CI, quero JUnit XML e artefatos de evidência
- [ ] JUnit XML válido; evidências e resumo em `run/craftai/runs/<id>/`.

### HS-14.3 — Como agente, quero o pacote de evidências completo em cada falha
- [ ] Conteúdo de [[Diagnóstico e Pacote de Evidências]] presente.

### HS-14.4 — Como mantenedor, quero medir flaky
- [ ] `--repeat N` reporta taxa de instabilidade por cenário; job de estabilidade documentado.

### HS-14.5 — Como desenvolvedor, quero reexecutar uma falha exatamente
- [ ] `run.json` completo; `--replay <run-id>` reexecuta com os mesmos parâmetros.

## Dependências
[[EP-10 Formato de Cenário e Intérprete GameTest]] · [[EP-11 Asserções Tipadas]] · [[EP-13 Testes Aprovados e Specs de Feature]]
