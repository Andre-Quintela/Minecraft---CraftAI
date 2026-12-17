---
tipo: adr
id: ADR-015
status: aceito
decisoes_origem: [D25]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Proteção de Testes Aprovados]]"]
---

# ADR-015 — Testes aprovados travados por manifesto de hash

## Status
Aceito (2026-12-16)

## Contexto
O risco mais sério da autonomia é o agente, diante de um teste falhando, **alterar o teste em vez do código** ("fazer o teste passar").

## Decisão
- Cenários têm dois estados: **rascunho** e **aprovado**.
- Um **manifesto versionado** guarda o hash de cada cenário aprovado (e das estruturas e golden images referenciadas).
- Se um cenário aprovado for alterado, a execução é marcada como **"teste modificado"** no resumo, no JUnit e no relatório, e a aprovação humana é exigida (comando explícito do desenvolvedor) para atualizar o manifesto.
- Testes novos entram como rascunho e não contam como regressão até serem aprovados.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Confiar só no review de PR | Zero mecanismo | Fácil passar despercebido | Proteção fraca |
| Testes imutáveis para o agente | Máxima proteção | Agente não pode evoluir testes nem quando correto | Rígido demais |

## Consequências
- A aprovação precisa de uma ação que o agente não execute sozinho. Ver mitigação e limites em [[Proteção de Testes Aprovados]] e [[Registro de Riscos]] R-08.
