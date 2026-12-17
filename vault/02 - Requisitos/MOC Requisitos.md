---
tipo: moc
status: vivo
tags: [craftai, tipo/moc]
criado: 2026-12-16
atualizado: 2026-12-16
---

# MOC — Requisitos

- [[Casos de Uso]]: UC-01 a UC-06, com a máquina de processamento como cenário de referência.
- [[Requisitos Funcionais]]: RF-01 a RF-41, com prioridade, fase, origem e épico.
- [[Requisitos Não Funcionais]]: RNF-01 a RNF-15.

## Rastreabilidade
```mermaid
flowchart LR
    D[Decisões D-x] --> ADR[ADRs]
    ADR --> RF[Requisitos RF/RNF]
    UC[Casos de Uso] --> RF
    RF --> EP[Épicos]
    EP --> HS[Histórias com critérios de aceite]
    RF --> C[Componentes]
```
Contexto: [[Escopo do MVP]] · [[Índice de ADRs]] · [[Backlog (MOC)]]
