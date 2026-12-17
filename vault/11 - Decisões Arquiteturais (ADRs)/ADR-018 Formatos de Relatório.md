---
tipo: adr
id: ADR-018
status: aceito
decisoes_origem: [D30]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Relatórios]]"]
---

# ADR-018 — Três formatos de relatório

## Status
Aceito (2026-12-16)

## Contexto
Cada execução tem três públicos: o agente (contexto limitado), o CI (formatos padrão) e o desenvolvedor humano (visual, evidências).

## Decisão
- **Resumo para o agente**: Markdown/JSON compacto, com referências a arquivos de evidência em vez de conteúdo bruto (F1).
- **JUnit XML** para CI (F2).
- **Relatório HTML estático** por execução, com screenshots, timeline de ticks, diffs e logs (F3).
- Overlay in-game fica fora do MVP.

## Consequências
- Um modelo de resultado interno único gera os três formatos ([[Persistência, Logs e Evidências]]).
