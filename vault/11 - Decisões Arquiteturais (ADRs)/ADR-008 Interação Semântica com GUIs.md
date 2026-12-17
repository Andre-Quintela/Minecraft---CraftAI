---
tipo: adr
id: ADR-008
status: aceito
decisoes_origem: [D13]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[GUIs e Menus]]", "[[EP-15 GUI Semântica]]"]
---

# ADR-008 — Interação semântica com GUIs, mais screenshot como evidência

## Status
Aceito (2026-12-16)

## Contexto
GUIs de máquinas são implementadas sobre `AbstractContainerMenu` (slots, botões, dados sincronizados). Clicar por coordenadas de pixel quebra com qualquer mudança de layout, escala de interface ou resolução.

## Decisão
O CraftAI interage com GUIs pela **camada semântica do menu** (slots, cliques em slot, botões do menu, dados sincronizados). A aparência é registrada como **screenshot da GUI aberta**, usada como evidência e, na regressão, opcionalmente comparada por golden image ([[ADR-009 Validação Visual Combinada por Modo]]).

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Input real por pixel | Testa layout | Extremamente frágil | Inviável para regressão |
| Semântica pura, sem captura | Simples | Nenhuma evidência visual | Contraria D3 |

## Consequências
- Widgets puramente client-side (sem representação no menu) não são cobertos semanticamente ([[Registro de Riscos]] R-05).
