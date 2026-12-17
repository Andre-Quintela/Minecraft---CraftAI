---
tipo: adr
id: ADR-010
status: aceito
decisoes_origem: [D17, D18]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Catálogo de Ferramentas MCP]]", "[[Modelo de Ameaças]]"]
---

# ADR-010 — Primitivas + cenários em lote; sem código arbitrário; comandos só em mundos de teste

## Status
Aceito (2026-12-16)

## Contexto
Um agente que monta uma arena com 40 chamadas `place_block` gasta muitos tokens e tempo. Executar scripts arbitrários dentro do jogo seria poderoso, mas abre uma superfície de segurança grande (o processo do jogo tem acesso ao disco e à rede).

## Decisão
1. Ferramentas MCP em **duas camadas**: primitivas atômicas para explorar e **execução de lotes e cenários declarativos** inteiros, com relatório.
2. **Nenhuma execução de código arbitrário** (scripts, JShell, eval).
3. **Comandos de jogo arbitrários** (`/give`, `/fill`, ...) são permitidos **apenas em mundos marcados como teste** e isolados ([[Isolamento de Mundos]]), com registro em auditoria.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Primitivas + script | Máxima flexibilidade | Execução arbitrária no processo do jogo | Risco de segurança |
| Só primitivas | Implementação simples | Mais tokens e latência | Ineficiente |
| Comandos por lista permitida | Mais seguro | Limitante na exploração | Isolamento já mitiga |

## Consequências
- A expressividade do formato de cenário passa a ser crítica, porque substitui scripts ([[Modelo de Cenário]]).
