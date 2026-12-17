---
tipo: epico
id: EP-04
fase: F0
prioridade: 4
status: backlog
tags: [craftai, tipo/epico, fase/f0]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-04 — Mod de exemplo

## Objetivo
Piloto com máquinas de referência e specs ([[Mod de Exemplo]], [[ADR-021 Mod de Exemplo como Piloto]]).

## Histórias
### HS-04.1 — Como desenvolvedor do CraftAI, quero o triturador implementado com spec
- [x] Triturador conforme a spec `docs/features/crusher.md` (R1–R10), validado via MCP.
- [x] Gerador criativo (baú: vanilla).

### HS-04.2 — Como desenvolvedor, quero bugs plantáveis por feature flag
- [x] Flags `single_output`, `free_energy`, `progress_not_saved`, `void_overflow`, `fast_processing` via `-Dcraftai_example.bugs` (textura errada fica para a F4 visual).

### HS-04.3 — Como desenvolvedor, quero gerador, tanque e bloco com estados visuais (F1)
- [ ] Elementos listados em [[Mod de Exemplo]] disponíveis antes do fim da F1.

## Dependências
[[EP-01 Fundação do Monorepo e Build]]
