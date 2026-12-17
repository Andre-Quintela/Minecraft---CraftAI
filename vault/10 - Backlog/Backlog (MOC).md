---
tipo: moc
status: vivo
tags: [craftai, tipo/moc, tipo/backlog]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Roadmap]]", "[[Requisitos Funcionais]]"]
---

# Backlog (MOC)

Ordem = prioridade. Épicos de F0–F2 têm histórias com critérios de aceite; F3–F4 serão detalhados no início da fase. Modelo: [[Template Épico]].

| # | Épico | Fase | Requisitos | Depende de |
|---|---|---|---|---|
| 1 | [[EP-01 Fundação do Monorepo e Build]] | F0 | RNF-05, RNF-13, RNF-15 | — |
| 2 | [[EP-02 Protocolo da Ponte]] | F0 | RF-39, RNF-03, RNF-10 | EP-01 |
| 3 | [[EP-03 Ciclo de Vida de Instâncias]] | F0 | RF-01–RF-05 | EP-02 |
| 4 | [[EP-04 Mod de Exemplo]] | F0 | — | EP-01 |
| 5 | [[EP-05 Primitivas de Mundo e Inspeção]] | F1 | RF-06, RF-07, RF-09–RF-15 | EP-03 |
| 6 | [[EP-06 Jogador Simulado e Controle de Tempo]] | F1 | RF-16, RF-19, RF-20 | EP-05 |
| 7 | [[EP-07 Ponte Cliente Mínima e Screenshot]] | F1 | RF-17, RF-23 | EP-03 |
| 8 | [[EP-08 Observabilidade e Resumo para o Agente]] | F1 | RF-21, RF-22, RF-24, RF-35, RF-38 | EP-05 |
| 9 | [[EP-09 Skills Básicas para Agentes]] | F1 | RNF-11, RNF-14 | EP-05, EP-07 |
| 10 | [[EP-10 Formato de Cenário e Intérprete GameTest]] | F2 | RF-26, RF-27 | EP-05, EP-06 |
| 11 | [[EP-11 Asserções Tipadas]] | F2 | RF-28 | EP-10 |
| 12 | [[EP-12 Da Exploração ao Teste]] | F2 | RF-29, RF-30 | EP-10, EP-11 |
| 13 | [[EP-13 Testes Aprovados e Specs de Feature]] | F2 | RF-31, RF-32 | EP-10 |
| 14 | [[EP-14 Regressão em CI e JUnit]] | F2 | RF-25, RF-33, RF-36 | EP-10, EP-11, EP-13 |
| 15 | [[EP-15 GUI Semântica]] | F3 | RF-18 | EP-07 |
| 16 | [[EP-16 Relatório HTML]] | F3 | RF-37 | EP-14 |
| 17 | [[EP-17 Sincronização Cliente-Servidor]] | F3 | RF-41 | EP-15 |
| 18 | [[EP-18 Golden Images]] | F4 | RF-34 | EP-07, EP-14 |
| 19 | [[EP-19 API Pública de Inspetores]] | F4 | RF-08, RF-40 | EP-05 |
| 20 | [[EP-20 Documentação e Comunidade]] | F4 | RNF-11 | — |
| 21 | [[EP-21 Migração para 26.3]] | F4 | RNF-05, RNF-15 | — |

## Dependências entre épicos do MVP
```mermaid
flowchart LR
    EP01 --> EP02 --> EP03
    EP01 --> EP04
    EP03 --> EP05 --> EP06
    EP03 --> EP07
    EP05 --> EP08
    EP05 & EP07 --> EP09
    EP05 & EP06 --> EP10 --> EP11
    EP10 & EP11 --> EP12
    EP10 --> EP13
    EP10 & EP11 & EP13 --> EP14
```

## Itens soltos (ainda sem épico)
- [ ] Escolher o nome final (checar Modrinth, CurseForge, GitHub) → EP-20
- [ ] Escolher o mod de terceiros para validação antes da 1.0 → EP-20
- [ ] Decidir Gradle Tooling API × CLI no [[Servidor MCP]] → EP-03
