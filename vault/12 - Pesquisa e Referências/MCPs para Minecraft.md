---
tipo: referencia
verificado_em: 2026-12-16
confiabilidade: listagem
tags: [craftai, tipo/referencia]
relacionados: ["[[Panorama de Soluções Existentes]]", "[[ADR-020 Construção do Zero com Foco em QA]]"]
---

# MCPs para Minecraft

> Fontes majoritariamente páginas de listagem (Modrinth, CurseForge) e READMEs; **informações autodeclaradas, não auditadas**.

| Projeto | Loader / versão | Arquitetura | Observações | Fonte |
|---|---|---|---|---|
| **yamcmcp** (YAM - MCP - Assistant Bridge) | Fabric + NeoForge, um jar por versão | MCP HTTP dentro do cliente (`127.0.0.1:25599/mcp`); `/yamc connect` gera comando para o Claude Code | Estado do jogo, inventário, mundo, registros, receitas de mods; ações. MIT | [moddex](https://moddex.gg/mod/yamc-mcp) |
| **BBMCP** | NeoForge 1.21.1 | MCP HTTP no cliente | "Ferramenta interna de desenvolvimento" para agentes de código; ferramentas de KubeJS | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/bbmcp) |
| **MCP Fabric** | Fabric 1.21.1–26.3 | Mod Fabric + servidor MCP Node/TS | 50+ ferramentas; MIT | [Modrinth](https://modrinth.com/mod/mcpfabric) |
| **MMCP** | Fabric | MCP HTTP no jogo + proxy stdio | Singleplayer ou servidores próprios | [Modrinth](https://modrinth.com/mod/mmcp) |
| **mcp-server-mod** (cuspymd) | Fabric 1.21.4 | MCP streamable HTTP no cliente | — | [Modrinth](https://modrinth.com/mod/mcp-server-mod) |
| **minecraft-mcp-server** (yuniko-software) | Vanilla 1.21.11 | Bot Mineflayer + MCP | Não lida com mods | [GitHub](https://github.com/yuniko-software/minecraft-mcp-server) |
| **mcmodding-mcp** | — | MCP de documentação de modding | Não controla o jogo; útil como complemento | [GitHub](https://github.com/OGMatrix/mcmodding-mcp) |

## Lições
- **Padrão dominante:** MCP embutido no cliente → cai no reinício; não inicia o jogo ([[ADR-004 Servidor MCP Externo em Java]]).
- Bots via protocolo (Mineflayer) não servem para modded NeoForge.
- Nenhum tem regressão, determinismo, evidências ou trava de testes.
