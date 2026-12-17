---
tipo: adr
id: ADR-020
status: aceito
decisoes_origem: [D33]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Posicionamento e Diferenciais]]", "[[MCPs para Minecraft]]"]
---

# ADR-020 — Construção do zero, com foco em QA

## Status
Aceito (2026-12-16)

## Contexto
Já existem mods MCP dentro do jogo, inclusive para NeoForge (yamcmcp, BBMCP; ver [[MCPs para Minecraft]]). Todos que encontramos embutem o MCP no cliente e nenhum é um framework de testes de regressão.

## Decisão
O CraftAI é construído **do zero**, com arquitetura própria (MCP externo, ponte servidor + cliente). Os projetos existentes servem como **referência de catálogo de ferramentas**, não como base de código.

## Alternativas consideradas
| Alternativa | Vantagens | Desvantagens | Motivo da rejeição |
|---|---|---|---|
| Fork do yamcmcp (MIT) | Ponte pronta | Arquitetura embutida; multi-loader que não queremos | Desalinhado com ADR-004 |
| Spike de avaliação antes | Decisão informada | Atrasa F0 | Usuário decidiu já |

## Consequências
- Mais trabalho inicial na ponte; controle total sobre o protocolo e a segurança.
