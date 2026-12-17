---
tipo: adr
id: ADR-003
status: aceito
decisoes_origem: [D4]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Modos de Uso (Exploratório x Regressão)]]", "[[Da Exploração ao Teste]]"]
---

# ADR-003 — Dois modos: exploratório e regressão gerada a partir da exploração

## Status
Aceito (2026-12-16)

## Contexto
Um agente controlando uma instância viva é flexível, mas lento, caro em tokens e não determinístico. Testes de regressão precisam ser rápidos, repetíveis e executáveis **sem IA** (inclusive em CI). O usuário não escreve testes hoje (D5), então o primeiro teste precisa sair quase de graça.

## Decisão
O CraftAI tem **dois modos de primeira classe**:
1. **Exploratório:** o agente dirige uma instância persistente via MCP para investigar e validar uma mudança.
2. **Regressão:** cenários determinísticos, headless, executáveis sem IA.

O mecanismo central do produto liga os dois: **o que o agente valida na exploração é gravado e refinado como cenário de regressão**.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Só exploratório | Mais simples | Sem regressão; cada validação custa tokens | Não atende à meta de suíte em CI (D7) |
| Só regressão | Determinístico | Agente precisa escrever testes "às cegas" | Alto atrito para quem não testa hoje |

## Consequências
- O formato de cenário precisa ser gerável por máquina e revisável por humanos ([[ADR-012 Cenários Declarativos sobre GameTest Nativo]]).
- As ferramentas MCP precisam registrar um trace de ações utilizável para gerar rascunhos ([[Da Exploração ao Teste]]).

## Rastreabilidade
- RF-24 a RF-28; [[EP-12 Da Exploração ao Teste]]
