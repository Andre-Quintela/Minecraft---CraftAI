---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-012 Cenários Declarativos sobre GameTest Nativo]]", "[[ADR-024 Cenários em YAML com JSON Schema]]", "[[Asserções Tipadas]]", "[[Runner de Cenários]]"]
---

# Modelo de Cenário

Formato: YAML validado por JSON Schema ([[ADR-024 Cenários em YAML com JSON Schema]]). O exemplo abaixo é um esboço; o schema final é definido na F2 ([[EP-10 Formato de Cenário e Intérprete GameTest]]).

## Exemplo: triturador do mod de exemplo
```yaml
craftai: 1                     # versão do formato
id: examplemod:crusher/basic_processing
title: Triturador transforma 1 minério em 2 pós em 200 ticks
spec: docs/features/crusher.md
covers: [R1, R2]               # regras da spec
status: approved               # draft | approved (a fonte da verdade da aprovação é o manifesto)
environment:
  time_of_day: 6000
  weather: clear
  gamerules: { doMobSpawning: false }
  seed: 12345
arena:
  size: [5, 3, 5]
  structure: examplemod:arenas/crusher_powered   # opcional (.nbt)
setup:
  - set_block: { pos: [2, 1, 2], block: examplemod:crusher, state: { facing: north } }
  - set_block: { pos: [1, 1, 2], block: examplemod:creative_generator }
  - set_block: { pos: [2, 1, 1], block: minecraft:chest }
steps:
  - time: freeze
  - insert: { target: [2, 1, 2], side: up, item: minecraft:iron_ore, count: 1 }
  - assert_eventually:
      within_ticks: 220
      that: { inventory: { target: [2, 1, 1], contains: { item: examplemod:iron_dust, count: 2 } } }
  - assert: { inventory: { target: [2, 1, 2], slot: 0, empty: true } }
  - assert: { energy: { target: [2, 1, 2], less_than: 10000 } }
  - assert: { logs: { level: ERROR, count: 0 } }
  - screenshot: { as: client, camera: { look_at: [2, 1, 2], distance: 4 }, name: crusher_after }  # evidência
```

## Conceitos
| Conceito | Descrição |
|---|---|
| `environment` | Mapeado para um `test_environment` (hora, clima, regras, seed) |
| `arena` | Tamanho da área do GameTest + structure template opcional ([[Arenas e Structure Templates]]) |
| `setup` | Passos executados antes dos `steps`, sem contar como asserção |
| `steps` | Ações e asserções em ordem; posições relativas à arena |
| `as` | Camada do jogador: `fake` (padrão) ou `client` ([[Jogador Simulado]]) |
| `covers` | Regras da spec cobertas (rastreabilidade, [[Specs de Feature]]) |

## Famílias de passos
- **Mundo:** `set_block`, `fill`, `remove_block`, `spawn_entity`.
- **Interação:** `use_item_on`, `insert`, `extract`, `gui_*` (F3).
- **Tempo:** `time: freeze|unfreeze`, `step: n`, `wait_until`.
- **Asserções:** `assert`, `assert_eventually`, `assert_never` (durante N ticks).
- **Evidência:** `screenshot`, `snapshot`.
- **Controle:** `repeat` (limitado), `parameters` (tabela de casos) — sem condicionais arbitrários (o formato não é uma linguagem de programação; ver [[ADR-010 Granularidade de Ferramentas e Comandos]]).

## Testes parametrizados
```yaml
parameters:
  - { input: minecraft:iron_ore, output: examplemod:iron_dust }
  - { input: minecraft:gold_ore, output: examplemod:gold_dust }
```
Cada linha vira um `test_instance` separado.
