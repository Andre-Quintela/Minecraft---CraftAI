---
tipo: epico
id: EP-01
fase: F0
prioridade: 1
status: backlog
tags: [craftai, tipo/epico, fase/f0]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-01 — Fundação do monorepo e build

## Objetivo
Repositório multi-módulo compilando, com CI básico e licença ([[Visão Geral da Arquitetura]]).

## Requisitos cobertos
RNF-05, RNF-13, RNF-15

## Decisões relacionadas
[[ADR-001 Open Source com Licença MIT]] · [[ADR-002 Alvo NeoForge 26.1]] · [[ADR-004 Servidor MCP Externo em Java]]

## Histórias
### HS-01.1 — Como contribuidor, quero clonar e compilar o projeto com um comando, para começar a contribuir
- [x] Dado um clone limpo com JDK 25, quando executo `./gradlew build`, então todos os módulos (`protocol`, `scenario-model`, `bridge`, `mcp-server`, `gradle-plugin`, `example-mod`) compilam. *(`scenario-model` entra na F2)*
- [x] LICENSE MIT, README mínimo e CONTRIBUTING presentes.

### HS-01.2 — Como mantenedor, quero CI rodando build e testes unitários a cada PR
- [x] Workflow de CI executa build + testes em Linux (`.github/workflows/ci.yml`; ainda não executado no GitHub).
- [ ] Checagem de licenças de dependências (RNF-13).

### HS-01.3 — Como desenvolvedor, quero adaptadores de versão isolados desde o início
- [ ] Pacote de adaptadores no `bridge` documentado; nenhuma classe fora dele importa APIs marcadas como voláteis (regra verificada por teste de arquitetura).

## Dependências
Nenhuma.
