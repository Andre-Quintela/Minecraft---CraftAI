---
tipo: epico
id: EP-09
fase: F1
prioridade: 9
status: backlog
tags: [craftai, tipo/epico, fase/f1]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-09 — Skills básicas para agentes

## Requisitos cobertos
RNF-11, RNF-14

## Decisões relacionadas
[[ADR-017 Distribuição via Plugin Gradle e Skills]] · [[Pacote de Skills para Agentes]]

## Histórias
### HS-09.1 — Como desenvolvedor, quero registrar o CraftAI no meu agente com um comando
- [ ] `./gradlew craftaiMcpConfig` gera a configuração MCP; o Claude Code enxerga as ferramentas.

### HS-09.2 — Como agente, quero uma skill para validar uma feature no jogo (UC-01)
- [ ] Skill aplicada ao triturador leva o agente a executar o UC-01 sem instruções adicionais. *(skill escrita em `skills/claude-code/craftai-validate-feature/`; falta validar numa sessão real do Claude Code)*

### HS-09.3 — Como usuário de outro agente, quero um AGENTS.md com as mesmas regras
- [x] `AGENTS.md` cobre as regras de [[Pacote de Skills para Agentes]].

## Dependências
[[EP-05 Primitivas de Mundo e Inspeção]] · [[EP-07 Ponte Cliente Mínima e Screenshot]]
