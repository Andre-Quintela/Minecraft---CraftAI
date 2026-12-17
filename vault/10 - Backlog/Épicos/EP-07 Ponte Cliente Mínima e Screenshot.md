---
tipo: epico
id: EP-07
fase: F1
prioridade: 7
status: backlog
tags: [craftai, tipo/epico, fase/f1]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-07 — Ponte cliente mínima e screenshot

## Requisitos cobertos
RF-17, RF-23

## Decisões relacionadas
[[ADR-022 Screenshot Antecipada no Roadmap]] · [[ADR-009 Validação Visual Combinada por Modo]] · [[Ponte Cliente]]

## Histórias
### HS-07.1 — Como MCP, quero uma conexão própria com o lado cliente
- [x] Ponte cliente faz handshake como lado `client` (uma conexão por processo; métodos de cliente e de servidor integrado na mesma conexão).

### HS-07.2 — Como agente, quero capturar uma screenshot com câmera posicionada
- [x] `screenshot` com `from`/`lookAt`, HUD oculto; aguarda chunks renderizados. *(FOV/distância: depois)*
- [x] Retorna caminho do arquivo e, se pedido, a imagem inline.

### HS-07.3 — Como agente, quero mover e orientar o jogador do cliente
- [ ] `client_player_move` e `client_look_at` funcionam em mundo de teste.

### HS-07.4 — Como agente, quero introspecção visual básica
- [ ] `inspect` inclui blockstate e modelo resolvido do bloco (quando disponível no cliente).

## Dependências
[[EP-03 Ciclo de Vida de Instâncias]]
