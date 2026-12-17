---
tipo: arquitetura
status: aceito
tags: [craftai, tipo/arquitetura]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Protocolo da Ponte]]", "[[Ciclo de Vida de Instâncias]]", "[[Fluxos de Execução]]", "[[Persistência, Logs e Evidências]]"]
---

# Visão Geral da Arquitetura

## Contexto (C4 nível 1)
```mermaid
flowchart LR
    Dev([Desenvolvedor]) -->|pede features, aprova testes| Agent[Agente de IA<br/>Claude Code, outros]
    Agent -->|MCP stdio| CraftAI[[CraftAI]]
    CraftAI -->|inicia via Gradle, controla| MC[(Minecraft 26.1<br/>NeoForge + mod em desenvolvimento)]
    Agent -->|edita código| Repo[(Repositório do mod)]
    CraftAI -->|lê specs, escreve cenários e evidências| Repo
    CI[CI<br/>GitHub Actions] -->|task Gradle| CraftAI
```

## Contêineres (C4 nível 2)
```mermaid
flowchart TB
    subgraph Host[Máquina do desenvolvedor / runner de CI]
        Agent[Agente de IA]
        subgraph MCPProc[Processo: Servidor MCP - Java 25]
            Tools[Ferramentas e Resources MCP]
            IM[Gerenciador de Instâncias]
            Rec[Gravador de Sessão]
            Rep[Gerador de Relatórios]
            Aud[Auditoria]
        end
        subgraph Gradle[Gradle + Plugin CraftAI]
            Tasks[Tasks: craftaiServe, craftaiTest, runs injetadas]
        end
        subgraph Game[Processo: Minecraft - cliente ou servidor dedicado]
            BS[Ponte Servidor<br/>mundo, FakePlayer, capabilities, ticks, logs]
            BC[Ponte Cliente<br/>câmera, screenshot, GUI]
            RS[Runner de Cenários<br/>função intérprete GameTest]
            Mod[Mod em desenvolvimento]
        end
        FS[(Repo do mod<br/>specs, cenários, .nbt, manifesto)]
        Run[(run/craftai/<br/>mundos, evidências, auditoria)]
    end
    Agent -- MCP stdio --> Tools
    IM -- executa --> Tasks
    Tasks -- lança --> Game
    IM <-- JSON-RPC / WebSocket localhost + token --> BS
    IM <-- JSON-RPC / WebSocket localhost + token --> BC
    BS --- RS
    RS --- Mod
    Rec --> FS
    Rep --> Run
    Aud --> Run
```

## Componentes e responsabilidades
| Componente | Responsabilidade principal | Linguagem | Fase |
|---|---|---|---|
| [[Servidor MCP]] | Interface com o agente; sessões; orquestração; relatórios; auditoria | Java | F0 |
| [[Ponte Servidor]] | Acesso ao mundo do lado servidor: blocos, entidades, capabilities, FakePlayer, tempo, logs | Java (mod) | F0–F1 |
| [[Ponte Cliente]] | Câmera, screenshot, jogador do cliente, GUI semântica | Java (mod) | F1 (mínima), F3 |
| [[Runner de Cenários]] | Interpretar cenários como GameTests nativos; avaliar asserções | Java (mod) | F2 |
| [[Plugin Gradle]] | Injetar a ponte em runs de dev; tasks; provisionar o MCP | Java/Kotlin DSL | F0 |
| [[Mod de Exemplo]] | Piloto, demo e teste de integração | Java (mod) | F0 |

## Organização do código (proposta de monorepo)
```
craftai/
├── protocol/        # contratos JSON-RPC, DTOs, versão do protocolo (compartilhado)
├── scenario-model/  # modelo de cenário, JSON Schema, validação (compartilhado)
├── bridge/          # mod NeoForge: ponte servidor + cliente + runner de cenários
├── mcp-server/      # servidor MCP (SDK Java oficial), gerenciador de instâncias
├── gradle-plugin/   # plugin Gradle
├── example-mod/     # mod de exemplo (piloto)
└── docs/            # documentação pública (inglês, futura)
```
Código dependente da versão do Minecraft fica isolado em pacotes de adaptadores dentro de `bridge/` (RNF-15).

## Princípios arquiteturais
1. **O processo do jogo é descartável; o MCP é persistente** ([[ADR-004 Servidor MCP Externo em Java]]).
2. **O executor é determinístico; a inteligência fica no agente** ([[ADR-014 CraftAI Não Altera Código-fonte]]).
3. **Nativo antes de próprio:** GameTest, capabilities, `/tick`, ModDevGradle.
4. **Contratos compartilhados** entre MCP e ponte num módulo único.
5. **Tudo auditável e reproduzível** ([[Auditoria e Reprodutibilidade]]).
