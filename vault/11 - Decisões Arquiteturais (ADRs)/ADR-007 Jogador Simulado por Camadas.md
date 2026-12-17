---
tipo: adr
id: ADR-007
status: aceito
decisoes_origem: [D10]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Jogador Simulado]]", "[[Ponte Servidor]]", "[[Ponte Cliente]]"]
---

# ADR-007 — Jogador simulado por camadas

## Status
Aceito (2026-12-16)

## Contexto
Muitas interações (usar item, clicar com o botão direito num bloco, inserir itens) podem ser feitas no servidor com um jogador falso, de forma rápida e determinística. GUIs, input e render só existem no cliente.

## Decisão
- **Camada servidor:** `FakePlayer` do NeoForge para lógica (interações com blocos e itens, uso de capabilities).
- **Camada cliente:** o jogador real do cliente para GUI, input e validação visual.
Cada ação declara em qual camada roda; o cenário pode misturar camadas.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Só jogador real | Máxima fidelidade | Lento, frágil, exige cliente sempre | Inviabiliza regressão headless |
| Só FakePlayer | Simples | Não valida GUI nem render | Contraria D3 |

## Consequências
- Diferenças de comportamento entre FakePlayer e jogador real podem esconder bugs ([[Registro de Riscos]] R-06).
