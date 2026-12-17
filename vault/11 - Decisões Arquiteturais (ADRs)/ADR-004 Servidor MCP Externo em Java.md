---
tipo: adr
id: ADR-004
status: aceito
decisoes_origem: [D14, D16]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Servidor MCP]]", "[[Protocolo da Ponte]]", "[[Ciclo de Vida de Instâncias]]"]
---

# ADR-004 — Servidor MCP externo, persistente, escrito em Java

## Status
Aceito (2026-12-16)

## Contexto
- Após mudanças de código (novos registros, blocos), **o jogo precisa reiniciar**; hot-swap não cobre tudo.
- Se o servidor MCP estiver embutido no mod (como em yamcmcp e BBMCP, ver [[MCPs para Minecraft]]), a conexão do agente cai a cada reinício e o MCP não consegue iniciar o próprio jogo.
- **Fato:** existe um SDK MCP oficial em Java (`io.modelcontextprotocol.sdk:mcp`, mantido com o Spring AI), que requer Java 17+ ([docs](https://java.sdk.modelcontextprotocol.io/latest/)).

## Decisão
O servidor MCP é um **processo externo e persistente**, iniciado pelo agente via stdio, escrito em **Java** com o SDK oficial. Ele gerencia o ciclo de vida das instâncias de jogo e conversa com o mod-ponte por socket local ([[Protocolo da Ponte]]).

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| MCP embutido no mod | Um componente só | Cai a cada reinício; não inicia o jogo | Incompatível com o ciclo editar→reiniciar |
| Servidor em TypeScript | SDK mais maduro; ecossistema grande | Exige Node; contratos duplicados | Atrito para modders Java |
| Kotlin | JVM; SDK oficial | Mais uma linguagem para contribuidores | Sem ganho decisivo |

## Consequências
- Positivas: stack única (Java 25) para todo o projeto; contratos do protocolo compartilhados num módulo comum; distribuição como jar.
- Negativas: o SDK Java pode receber novidades do protocolo depois do SDK TypeScript ([[Registro de Riscos]] R-09).
- O servidor MCP precisa de reconexão automática e estado de sessão que sobreviva ao reinício do jogo ([[Sessões, Erros e Timeouts]]).
