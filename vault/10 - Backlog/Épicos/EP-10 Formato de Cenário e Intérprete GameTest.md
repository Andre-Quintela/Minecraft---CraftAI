---
tipo: epico
id: EP-10
fase: F2
prioridade: 10
status: backlog
tags: [craftai, tipo/epico, fase/f2]
criado: 2026-12-16
atualizado: 2026-12-17
---

# EP-10 — Formato de cenário e intérprete GameTest

## Requisitos cobertos
RF-26, RF-27

## Decisões relacionadas
[[ADR-012 Cenários Declarativos sobre GameTest Nativo]] · [[ADR-024 Cenários em YAML com JSON Schema]]

## Histórias
### HS-10.1 — Como arquiteto, quero validar a integração com GameTest num spike
- [x] Critérios do spike de [[Integração com GameTest Nativo]] atendidos com cenários em YAML.

### HS-10.2 — Como agente, quero validar um cenário antes de rodar
- [x] `scenario_validate` aponta erros com linha e caminho no YAML; JSON Schema publicado como Resource. *(schema gerado de `ScenarioFormat`: Resource `craftai://scenario-schema`, ferramenta `scenario_schema`, arquivo `docs/schema/scenario-v1.schema.json`)*

### HS-10.3 — Como agente, quero executar um cenário na instância persistente ou numa efêmera
- [x] `scenario_run` retorna resultado por passo; posições relativas à arena. *(na instância persistente, em arena reservada e limpa)*

### HS-10.4 — Como CI, quero que cenários aprovados sejam test instances nativos
- [x] Cenários aparecem e rodam via `/test` e via servidor de GameTest.

### HS-10.5 — Como agente, quero testes parametrizados
- [x] Bloco `parameters` gera uma instância por linha, com nome identificável.

## Dependências
[[EP-05 Primitivas de Mundo e Inspeção]] · [[EP-06 Jogador Simulado e Controle de Tempo]]
