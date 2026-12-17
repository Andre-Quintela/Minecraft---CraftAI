---
tipo: adr
id: ADR-022
status: aceito
decisoes_origem: [D36]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Roadmap]]", "[[EP-07 Ponte Cliente Mínima e Screenshot]]"]
---

# ADR-022 — Ponte de cliente mínima com screenshot já na fase F1

## Status
Aceito (2026-12-16). O usuário alterou a ordem proposta, que deixava todo o cliente para F3.

## Contexto
A proposta original deixava o cliente para depois da regressão de servidor, por ser a parte mais arriscada. O usuário considera a evidência visual crítica desde o início.

## Decisão
A fase F1 inclui uma **ponte de cliente mínima**: conectar, posicionar a câmera e **capturar screenshots**. A GUI semântica fica em F3; golden images em F4.

## Consequências
- O risco técnico do cliente é antecipado (bom para descobrir problemas cedo; F1 fica maior).
- Exploração ganha evidência visual (introspecção + visão do LLM, [[ADR-009 Validação Visual Combinada por Modo]]) já em F1.
