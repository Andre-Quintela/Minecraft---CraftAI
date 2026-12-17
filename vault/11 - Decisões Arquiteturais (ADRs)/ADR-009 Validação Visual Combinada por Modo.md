---
tipo: adr
id: ADR-009
status: aceito
decisoes_origem: [D12]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Validação Visual]]", "[[ADR-013 IA Não Reprova Regressão]]"]
---

# ADR-009 — Validação visual combinada por modo

## Status
Aceito (2026-12-16)

## Contexto
Existem três formas de validar render: (A) **introspecção de estado** (blockstate, modelo resolvido, textura atribuída), que é determinística mas não vê "o que parece errado"; (B) **screenshot avaliada por visão do LLM**, que pega o que um humano pegaria mas não é determinística; (C) **comparação com golden image**, determinística mas sensível a câmera, luz, FOV e hora do dia.

## Decisão
- **Modo exploratório:** A + B.
- **Modo regressão:** A + C, sempre numa **cena de captura controlada** (câmera fixa, hora travada, sem clima, configurações gráficas fixas, ver [[Validação Visual]]).
- B nunca reprova regressão ([[ADR-013 IA Não Reprova Regressão]]).

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Só A + screenshot como evidência | Simples | Sem regressão visual | Metade dos bugs é visual (D3) |
| Golden image já no MVP | Regressão visual cedo | Alto custo de estabilização | Adiado para F4 ([[Roadmap]]) |

## Consequências
- Golden images dependem de GPU, driver e configurações: exigem tolerância e ambiente de captura padronizado ([[Registro de Riscos]] R-03).
