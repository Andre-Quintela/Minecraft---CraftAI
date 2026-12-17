---
tipo: epico
id: EP-06
fase: F1
prioridade: 6
status: backlog
tags: [craftai, tipo/epico, fase/f1]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-06 — Jogador simulado e controle de tempo

## Requisitos cobertos
RF-16, RF-19, RF-20, RNF-02

## Decisões relacionadas
[[ADR-007 Jogador Simulado por Camadas]] · [[ADR-011 Controle de Tempo Determinístico]]

## Histórias
### HS-06.1 — Como agente, quero que um FakePlayer use itens e interaja com blocos
- [x] `player_use` (e `player_break`) com item na mão, alvo, face e agachado; resultado da interação retornado.

### HS-06.2 — Como agente, quero congelar e avançar o tempo exatamente
- [x] `time_control step` / `wait_ticks` avançam exatamente N ticks (verificado pelo gameTime e pelo progresso do triturador).
- [ ] `sprint` avança N ticks e informa progresso.

### HS-06.3 — Como agente, quero esperar uma condição com limite
- [ ] `wait_until` com condição tipada e `maxTicks` obrigatório; retorna o tick em que a condição foi satisfeita ou `TIMEOUT`.

## Dependências
[[EP-05 Primitivas de Mundo e Inspeção]]
