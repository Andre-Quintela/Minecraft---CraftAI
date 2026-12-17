---
tipo: adr
id: ADR-014
status: aceito
decisoes_origem: [D24, D27]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Ciclo Agêntico e Responsabilidades]]", "[[Limites de Iteração e Escalonamento]]"]
---

# ADR-014 — O CraftAI não altera código-fonte; divisão IA × determinístico

## Status
Aceito (2026-12-16)

## Contexto
O agente (Claude Code e similares) já planeja, diagnostica e edita código, com um sistema de permissões próprio. Dar ao CraftAI capacidade de editar código duplicaria a função e criaria uma segunda superfície de risco.

## Decisão
1. O CraftAI **não escreve código-fonte do mod**. Ele escreve apenas **cenários, estruturas e rascunhos** numa pasta designada.
2. Divisão de responsabilidades:
   - **IA (agente):** planejar testes, diagnosticar, corrigir código.
   - **CraftAI (determinístico):** executar, observar, validar asserções, coletar evidências, reexecutar.
3. O ciclo corrigir → reexecutar tem limite **configurável, padrão 3 falhas na mesma asserção**; depois disso o agente para e entrega um relatório de diagnóstico.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| CraftAI somente leitura (nem testes) | Superfície mínima | Agente precisa gravar tudo | Atrito na geração de testes |
| CraftAI propõe patches de código | Ciclo mais "completo" | Duplica o agente; risco | Fora da responsabilidade |
| Sem limite de iterações | Mais autonomia | Loops caros | Custo e risco |
| Sempre 1 iteração | Controle máximo | Pouca autonomia | Contraria D7 |

## Consequências
- O limite de iterações é **orientação para o agente** (skills) e não pode ser imposto tecnicamente pelo CraftAI, que não controla o agente; o CraftAI conta falhas consecutivas e sinaliza no resumo ([[Limites de Iteração e Escalonamento]]).
