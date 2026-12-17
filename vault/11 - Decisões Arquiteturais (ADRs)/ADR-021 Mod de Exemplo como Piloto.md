---
tipo: adr
id: ADR-021
status: aceito
decisoes_origem: [D34]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Mod de Exemplo]]", "[[EP-04 Mod de Exemplo]]"]
---

# ADR-021 — Mod de exemplo do próprio CraftAI como piloto

## Status
Aceito (2026-12-16)

## Contexto
O framework precisa de um mod real para ser validado. Exemplos concretos de bugs do usuário não foram fornecidos durante a entrevista.

## Decisão
O piloto é um **mod de exemplo (sandbox)** mantido no repositório do CraftAI, com máquinas de referência que servem de demo, de teste de integração do próprio framework e de cenário de referência ([[Casos de Uso]]).

## Consequências
- Risco de "encaixe perfeito": máquinas que nós projetamos tendem a caber no framework. **Mitigação:** validar com pelo menos um mod de terceiros (inspeção somente leitura) antes da 1.0 ([[Registro de Riscos]] R-10).
