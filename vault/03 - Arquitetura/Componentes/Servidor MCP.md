---
tipo: componente
componente: mcp-server
linguagem: Java 25
fase_introducao: F0
status: aceito
tags: [craftai, tipo/componente, componente/mcp]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-004 Servidor MCP Externo em Java]]", "[[Catálogo de Ferramentas MCP]]", "[[Ciclo de Vida de Instâncias]]"]
---

# Servidor MCP

## Responsabilidades
- Expor ferramentas e Resources MCP ao agente via **stdio** ([[Catálogo de Ferramentas MCP]], [[Resources MCP]]).
- Gerenciar instâncias: iniciar via Gradle, conectar, reconectar, detectar crash, encerrar ([[Ciclo de Vida de Instâncias]]).
- Manter sessões que sobrevivem a reinícios do jogo ([[Sessões, Erros e Timeouts]]).
- Gravar o trace da exploração e gerar rascunhos de cenário ([[Da Exploração ao Teste]]).
- Gerar relatórios e montar pacotes de evidências ([[Relatórios]]).
- Registrar auditoria ([[Auditoria e Reprodutibilidade]]).
- Gerar o token de sessão e validar a ponte ([[ADR-019 Isolamento e Segurança da Ponte]]).

## Não é responsabilidade
- Editar código-fonte ([[ADR-014 CraftAI Não Altera Código-fonte]]).
- Avaliar asserções dentro do jogo (é do [[Runner de Cenários]]).

## Interfaces
| Interface | Direção | Protocolo | Consumidor |
|---|---|---|---|
| MCP | Agente → MCP | MCP stdio (SDK Java oficial) | Claude Code, outros |
| Ponte | MCP ↔ jogo | [[Protocolo da Ponte]] | Ponte Servidor/Cliente |
| Gradle | MCP → Gradle | processo (Gradle Tooling API ou CLI — a decidir) | Plugin Gradle |

## Dependências
SDK MCP Java (`io.modelcontextprotocol.sdk`), módulos `protocol` e `scenario-model`.

## Questões abertas
- Gradle Tooling API (controle fino, eventos) × CLI (simples). Tendência: Tooling API.
