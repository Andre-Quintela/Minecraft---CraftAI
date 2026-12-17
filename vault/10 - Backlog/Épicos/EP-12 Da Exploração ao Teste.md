---
tipo: epico
id: EP-12
fase: F2
prioridade: 12
status: backlog
tags: [craftai, tipo/epico, fase/f2]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-12 — Da exploração ao teste

## Requisitos cobertos
RF-29, RF-30

## Decisões relacionadas
[[ADR-003 Modos Exploratório e Regressão]] · [[ADR-025 Captura de Arena a partir da Exploração]] · [[Da Exploração ao Teste]]

## Histórias
### HS-12.1 — Como agente, quero gravar minha sessão exploratória
- [x] `recording_start/stop` grava o trace em `sessions/<id>/trace.jsonl`, inclusive através de reinícios.

### HS-12.2 — Como agente, quero um rascunho de cenário gerado do trace
- [x] `recording_to_draft` aplica as regras do gravador; leituras viram asserções candidatas; salvo em `_drafts/`.

### HS-12.3 — Como agente, quero capturar a arena
- [x] `arena_capture` gera passos ou .nbt conforme ADR-025, com resumo textual do .nbt.

### HS-12.4 — Como desenvolvedor, quero prova de reprodutibilidade
- [ ] Rascunho só é proposto para aprovação depois de passar numa instância limpa. *(orientado pela skill e pelo `nextStep`; sem verificação automática)*

## Dependências
[[EP-10 Formato de Cenário e Intérprete GameTest]] · [[EP-11 Asserções Tipadas]]
