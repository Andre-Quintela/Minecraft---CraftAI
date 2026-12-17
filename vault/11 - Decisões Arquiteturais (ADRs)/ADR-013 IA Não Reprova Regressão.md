---
tipo: adr
id: ADR-013
status: aceito
decisoes_origem: [D21]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Asserções Tipadas]]", "[[Validação Visual]]"]
---

# ADR-013 — Avaliações feitas por IA nunca reprovam a regressão

## Status
Aceito (2026-12-16)

## Contexto
Avaliações de LLM (por exemplo, "essa screenshot parece correta?") são não determinísticas, custam tokens e não podem rodar em CI sem IA.

## Decisão
Só **asserções tipadas e determinísticas** podem reprovar um teste de regressão. Avaliações de IA servem apenas ao **modo exploratório**, para produzir evidências e alertas.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| IA como warning no CI | Mais cobertura | Exige IA no CI; ruído | Mantém CI simples e sem custo |
| IA reprova acima de um limiar | Cobertura visual | Flaky por natureza | Contraria RNF-02 |

## Consequências
- Bugs puramente estéticos só entram na regressão via golden image (F4) ou introspecção.
