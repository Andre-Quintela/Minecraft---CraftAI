---
tipo: adr
id: ADR-011
status: aceito
decisoes_origem: [D19]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Controle de Tempo e Determinismo]]"]
---

# ADR-011 — Controle de tempo como base do determinismo

## Status
Aceito (2026-12-16)

## Contexto
**Fato:** o Minecraft tem o comando `/tick`, com `freeze`, `step` e `sprint`. Esperas por tempo real ("aguarde 5 s") produzem testes flaky, porque o TPS varia com a máquina.

## Decisão
Controle de tempo é uma **capacidade de primeira classe**: na regressão, cenários rodam com o tempo congelado e avançam **N ticks exatos**; processos longos usam `sprint`. Esperas são sempre expressas em ticks e com limite ("até a condição X, no máximo N ticks"). A exploração pode usar tempo real.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Só tempo real + timeouts | Simples | Flaky; dependente de hardware | Contraria RNF-02 |

## Consequências
- Interação com o loop de ticks do GameTest precisa ser validada num spike ([[Registro de Riscos]] R-02).
