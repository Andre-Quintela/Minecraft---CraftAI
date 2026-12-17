---
tipo: epico
id: EP-15
fase: F3
prioridade: 15
status: em-andamento
tags: [craftai, tipo/epico, fase/f3]
criado: 2026-12-16
atualizado: 2026-12-17
---

# EP-15 — GUI semântica

> Épico de F3, adiantado: a parte de servidor (lógica do menu) foi entregue em 2026-12-17; a parte de cliente segue aberta.

## Objetivo
Operar GUIs de máquinas pela camada de menu, com screenshot ([[GUIs e Menus]]).

## Histórias
- [x] **HS-15.1 — Abrir e ler o menu:** `gui_open` abre o menu de um bloco (clique real ou `MenuProvider`) e devolve
  tipo, slots (bloco/jogador), cursor e data slots. *Aceite:* triturador abre com 38 slots e data `[0, 200, E, 10000]`.
- [x] **HS-15.2 — Operar slots e botões:** `gui_click` (pickup, quick_move, swap, throw, pickup_all, clone, quick_craft)
  e `gui_button`. *Aceite:* shift+clique leva minério à entrada, terra é recusada, saída só retira, clique fora solta o item.
- [x] **HS-15.3 — GUI em cenários:** passos `gui_*` e condição `gui`, com sessão própria por execução e estado do menu
  nas evidências. *Aceite:* `crusher/gui.yaml` passa no GameTest e falha com `gui_accepts_any`.
- [x] **HS-15.4 — Gravação:** `recording_to_draft` converte `gui_*` em passos e `gui_state` em asserções candidatas.
- [x] **HS-15.5 — GUI no cliente:** `gui_open {as: player}` abre a tela real com o jogador do cliente (pelo clique
  real do mod, que chama `openMenu`); `screenshot {gui: true}` captura a tela aberta; `gui_close` fecha também no cliente.
- [ ] **HS-15.6 — Papéis de slot declarados pelo mod** (input/output) via API de inspetores.

## Requisitos cobertos
RF-18

## Decisões relacionadas
[[ADR-008 Interação Semântica com GUIs]]

## Riscos
Ver [[Registro de Riscos]].
