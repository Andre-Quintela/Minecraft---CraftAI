---
tipo: adr
id: ADR-016
status: aceito
decisoes_origem: [D26]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Specs de Feature]]", "[[Diagnóstico e Pacote de Evidências]]"]
---

# ADR-016 — Specs de feature no repositório definem o comportamento esperado

## Status
Aceito (2026-12-16)

## Contexto
Sem especificação, o agente não distingue bug de intenção (uma máquina que leva 200 ticks é bug ou é de propósito?). O pedido feito numa sessão do agente se perde quando a sessão termina.

## Decisão
O comportamento esperado vem de **specs de feature curtas, versionadas no repositório do mod** (ver [[Template Spec de Feature]]), com regras verificáveis e valores de referência. Cada cenário declara quais regras da spec cobre, formando a cadeia **spec → cenário → execução → evidência**.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| O pedido do usuário na sessão | Zero atrito | Efêmero | Sem rastreabilidade |
| Os próprios testes como spec | Sem documento extra | Não explica intenção | Ambíguo para o diagnóstico |

## Consequências
- O agente deve criar ou atualizar a spec antes de gerar cenários (orientação nas skills, [[Pacote de Skills para Agentes]]).
- Specs são documentos do mod do usuário, não deste Vault.
