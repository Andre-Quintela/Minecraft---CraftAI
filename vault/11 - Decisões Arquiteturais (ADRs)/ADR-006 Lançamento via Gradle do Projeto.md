---
tipo: adr
id: ADR-006
status: aceito
decisoes_origem: [D11]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Plugin Gradle]]", "[[Ciclo de Vida de Instâncias]]"]
---

# ADR-006 — Instâncias lançadas pelo Gradle do projeto do mod

## Status
Aceito (2026-12-16)

## Contexto
O agente altera o código-fonte e precisa testar **exatamente** essa versão. O ModDevGradle já oferece run configurations de cliente, servidor e GameTest que carregam o mod direto do código compilado.

## Decisão
O servidor MCP inicia instâncias executando as **tasks Gradle de run do próprio projeto** (cliente, servidor, gametest), com configuração injetada pelo [[Plugin Gradle]] do CraftAI. A instância persistente aceita hot-swap de classes quando possível.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Instância separada (jar copiado para launcher) | Igual ao usuário final | Build + cópia a cada ciclo; mais lento | Ciclo de desenvolvimento lento |
| Os dois | Testes de compatibilidade com modpack | Escopo maior | Adiado para pós-MVP |

## Consequências
- Primeira inicialização depende do tempo de configuração do Gradle (mitigar com daemon e configuration cache; medir em RNF-01).
- O CraftAI fica acoplado ao ModDevGradle; projetos com outro plugin de build não são suportados no MVP.
