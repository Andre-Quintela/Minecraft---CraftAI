---
tipo: epico
id: EP-05
fase: F1
prioridade: 5
status: backlog
tags: [craftai, tipo/epico, fase/f1]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-05 — Primitivas de mundo e inspeção

## Objetivo
O agente lê e altera o mundo e as máquinas ([[Catálogo de Ferramentas MCP]]).

## Requisitos cobertos
RF-06, RF-07, RF-09 a RF-15

## Decisões relacionadas
[[ADR-010 Granularidade de Ferramentas e Comandos]] · [[Inspeção de Mods de Terceiros]]

## Histórias
### HS-05.1 — Como agente, quero ler e escrever blocos e regiões
- [x] `world_get_blocks` e `world_set_blocks` com blockstate e NBT; regiões com limite (32 768) e corte por `limit`.

### HS-05.2 — Como agente, quero manipular inventários, energia e fluidos via capabilities
- [x] Leitura (`inspect`), inserção e extração por lado para itens e energia; erro claro se o bloco não expõe a capability. *(fluidos: só leitura por enquanto)*

### HS-05.3 — Como agente, quero uma visão consolidada de um bloco
- [ ] `inspect` retorna capabilities, campos de inspetor (API interna) e NBT resumido. *(capabilities + NBT feitos; API de inspetores na F4)*

### HS-05.4 — Como agente, quero executar várias ações numa chamada
- [x] `batch_execute` com `stopOnError` e resultado por ação.

### HS-05.5 — Como agente, quero descobrir versões, mods e registros
- [ ] Resources `instance/info`, `mods`, `registry/*` paginados ([[Resources MCP]]).

### HS-05.6 — Como agente, quero rodar comandos só em mundo de teste
- [x] `command_run` em mundo não marcado → `NOT_TEST_WORLD`.

## Dependências
[[EP-03 Ciclo de Vida de Instâncias]]
