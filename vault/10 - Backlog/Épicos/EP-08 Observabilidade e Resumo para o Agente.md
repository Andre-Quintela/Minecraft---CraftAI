---
tipo: epico
id: EP-08
fase: F1
prioridade: 8
status: backlog
tags: [craftai, tipo/epico, fase/f1]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-08 — Observabilidade e resumo para o agente

## Requisitos cobertos
RF-21, RF-22, RF-24, RF-35, RF-38, RNF-06, RNF-07

## Decisões relacionadas
[[ADR-018 Formatos de Relatório]] · [[ADR-019 Isolamento e Segurança da Ponte]]

## Histórias
### HS-08.1 — Como agente, quero consultar logs filtrados
- [ ] `logs_query` por nível, logger, regex e intervalo de ticks/tempo, com limite de linhas.

### HS-08.2 — Como agente, quero ser avisado de exceções e mudanças relevantes
- [ ] `events_poll` retorna exceções e mudanças em regiões observadas desde o último poll. *(logs/exceções com cursor feitos; regiões observadas pendentes)*

### HS-08.3 — Como agente, quero snapshots e diffs de região
- [x] `snapshot_region` e `snapshot_diff` com saída compacta.

### HS-08.4 — Como desenvolvedor, quero auditoria de toda ação
- [ ] Cada chamada de ferramenta gera linha JSONL com os campos de [[Auditoria e Reprodutibilidade]].

### HS-08.5 — Como agente, quero um resumo compacto de cada operação longa
- [ ] Formato de [[Relatórios]] (resumo); conteúdo pesado sempre por referência.

## Dependências
[[EP-05 Primitivas de Mundo e Inspeção]]
