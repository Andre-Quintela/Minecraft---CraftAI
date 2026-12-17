---
tipo: epico
id: EP-16
fase: F3
prioridade: 16
status: backlog
tags: [craftai, tipo/epico, fase/f3]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-16 — Relatório HTML

> Épico de fase posterior ao MVP: histórias serão detalhadas no início da fase F3.

## Objetivo
Relatório estático por execução com timeline, esperado × obtido e screenshots ([[Relatórios]]).

## Estado (2026-12-16) — primeira versão antecipada
- [x] `report.html` autocontido (sem JS nem recursos externos, tema claro/escuro): resumo, índice, passo que falhou com
  esperado × obtido, todos os passos e evidências da falha (logs, blocos e entidades da arena).
- [x] Gerado pela regressão (`craftaiTest` → `build/craftai/gametest/report.html`, mesmo quando falha) e por cada
  `scenario_run` (`run/craftai/reports/<ts>-<fonte>/report.html`). Renderizador único: `HtmlReport` (`scenario-model`).
- [ ] Screenshots lado a lado e timeline por tick (dependem de passos de cliente, F3).

## Requisitos cobertos
RF-37

## Decisões relacionadas
[[ADR-018 Formatos de Relatório]]

## Riscos
Ver [[Registro de Riscos]].
