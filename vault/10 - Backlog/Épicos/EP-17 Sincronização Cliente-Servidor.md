---
tipo: epico
id: EP-17
fase: F3
prioridade: 17
status: em-andamento
tags: [craftai, tipo/epico, fase/f3]
criado: 2026-12-16
atualizado: 2026-12-17
---

# EP-17 — Sincronização cliente-servidor

> Épico de F3. A checagem de sincronização de menus ao vivo foi entregue em 2026-12-17; cliente headless em CI segue aberto.

## Objetivo
Verificar que o cliente exibe o que o servidor calcula (barras de progresso, valores de energia) e rodar cenários com cliente headless em CI ([[CI e Execução Headless]]).

## Histórias
- [x] **HS-17.1 — Menu exibido = menu do servidor:** com `gui_open {as: player}` (instância client), `gui_state` compara
  o menu do cliente (tipo, todos os slots, cursor, data slots) com o do servidor e devolve `sync {inSync, clientTicks,
  differences}`, esperando a convergência dos pacotes (padrão 2 s). *Aceite:* triturador processando, 3 leituras em
  sincronia em 1 tick de cliente; screenshot da tela confere com os data slots.
- [ ] **HS-17.2 — Sincronização em cenários de regressão:** exige cliente no CI (headless/Xvfb ou MC-Runtime-Test).
- [ ] **HS-17.3 — Valores exibidos fora de menus** (HUD, tooltips, block entity renderers): só por screenshot/golden image (F4).

## Requisitos cobertos
RF-41

## Decisões relacionadas
[[ADR-005 Topologias e Estratégia de Instâncias]]

## Riscos
Ver [[Registro de Riscos]].
