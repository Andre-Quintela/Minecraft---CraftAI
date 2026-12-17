---
tipo: epico
id: EP-19
fase: F4
prioridade: 19
status: em-andamento
tags: [craftai, tipo/epico, fase/f4]
criado: 2026-12-16
atualizado: 2026-12-17
---

# EP-19 — API pública de inspetores

> Épico de fase posterior ao MVP: histórias serão detalhadas no início da fase F4.

## Objetivo
Estabilizar e publicar a API para mods registrarem campos e ações ([[Inspeção de Mods de Terceiros]]); ações genéricas no MCP ([[Descoberta e Ferramentas Dinâmicas]]).

## Estado (2026-12-17)
Contrato por IMC implementado e validado no mod de exemplo ([[ADR-026 Inspetores por IMC sem Dependência]], aceito):
campos em `inspect.inspector`, condição `inspector`, ferramenta e passo `inspector_action`; guia em `docs/inspetores.md`.
Pendente: validação com um mod de terceiros (MysticRealm) e congelar o contrato para a 1.0.

## Requisitos cobertos
RF-08, RF-40, RNF-09

## Decisões relacionadas
[[ADR-001 Open Source com Licença MIT]]

## Riscos
Ver [[Registro de Riscos]].
