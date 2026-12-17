---
tipo: epico
id: EP-11
fase: F2
prioridade: 11
status: backlog
tags: [craftai, tipo/epico, fase/f2]
criado: 2026-12-16
atualizado: 2026-12-16
---

# EP-11 — Asserções tipadas

## Requisitos cobertos
RF-28

## Decisões relacionadas
[[ADR-013 IA Não Reprova Regressão]] · [[Asserções Tipadas]]

## Histórias
### HS-11.1 — Como agente, quero asserções de bloco, inventário, energia, fluido e entidade
- [x] Todas as famílias de F2 de [[Asserções Tipadas]] implementadas, com esperado × obtido.

### HS-11.2 — Como agente, quero asserções temporais
- [x] `assert_eventually`, `assert_never`, `stable` com limites em ticks.

### HS-11.3 — Como agente, quero asserções sobre logs e exceções
- [x] "Nenhum ERROR", "nenhuma exceção", "mensagem por regex" no intervalo do cenário.

### HS-11.4 — Como mantenedor, quero que o CraftAI detecte os bugs plantados
- [x] Cada bug plantado do [[Mod de Exemplo]] faz pelo menos um cenário falhar com mensagem útil. *(5/5, medido via `craftaiTest`)*

## Dependências
[[EP-10 Formato de Cenário e Intérprete GameTest]]
