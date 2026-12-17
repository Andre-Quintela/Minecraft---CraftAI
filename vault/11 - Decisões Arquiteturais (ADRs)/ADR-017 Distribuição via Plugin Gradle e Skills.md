---
tipo: adr
id: ADR-017
status: aceito
decisoes_origem: [D28, D29]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Plugin Gradle]]", "[[Pacote de Skills para Agentes]]"]
---

# ADR-017 — Distribuição via plugin Gradle; núcleo MCP agnóstico + skills

## Status
Aceito (2026-12-16)

## Contexto
O modder já usa Gradle (ModDevGradle) e JDK. O mod-ponte **nunca** pode ir parar no jar publicado do mod. O valor do fluxo depende do agente saber usar o CraftAI corretamente.

## Decisão
1. **Instalação via plugin Gradle**: injeta o mod-ponte apenas nas run configurations de desenvolvimento, cria tasks (por exemplo `craftaiTest`, `craftaiServe`) e provê o servidor MCP.
2. **Integração com agentes**: núcleo MCP agnóstico + **pacote de skills e instruções** (Claude Code primeiro; `AGENTS.md` genérico para outros agentes).

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Dependência manual + jar | Menos "mágica" | Mais passos; risco de empacotar a ponte | Atrito e risco |
| Template de projeto (MDK) | Ótimo para projetos novos | Ruim para mods existentes | Cobertura parcial |
| Só MCP, sem skills | Menos manutenção | Agente usa mal o fluxo | Valor menor |
| Foco exclusivo em Claude Code | Integração profunda | Fecha o público | Contraria ADR-001 |

## Consequências
- Meta de usabilidade: instalação em até 3 passos (RNF-11).
- O plugin precisa acompanhar as versões do ModDevGradle.
