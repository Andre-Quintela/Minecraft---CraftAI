---
tipo: epico
id: EP-13
fase: F2
prioridade: 13
status: backlog
tags: [craftai, tipo/epico, fase/f2]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-13 — Testes aprovados e specs de feature

## Requisitos cobertos
RF-31, RF-32

## Decisões relacionadas
[[ADR-015 Trava de Testes Aprovados]] · [[ADR-016 Specs de Feature como Fonte da Verdade]]

## Histórias
### HS-13.1 — Como desenvolvedor, quero aprovar cenários com um comando
- [x] `./gradlew craftaiApprove --scenario <id>` atualiza o manifesto com hashes do cenário e dos assets.

### HS-13.2 — Como desenvolvedor, quero ser avisado quando um aprovado mudar
- [x] Execução local e CI marcam "teste modificado" e falham na regressão ([[Regressão e CI]]).

### HS-13.3 — Como agente, quero ver a cobertura das specs
- [x] Resource `craftai://specs` lista regras sem cenário. *(e a ferramenta equivalente `spec_coverage`)*

### HS-13.4 — Como desenvolvedor, quero recomendações de proteção extra
- [x] Documentação de CODEOWNERS e de regras de permissão do agente ([[Proteção de Testes Aprovados]]).

## Dependências
[[EP-10 Formato de Cenário e Intérprete GameTest]]
