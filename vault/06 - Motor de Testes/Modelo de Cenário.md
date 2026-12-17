---
tipo: testes
status: aceito
tags: [craftai, tipo/testes, fase/f2]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[ADR-012 Cenários Declarativos sobre GameTest Nativo]]", "[[ADR-024 Cenários em YAML com JSON Schema]]", "[[Asserções Tipadas]]", "[[Runner de Cenários]]", "[[Proteção de Testes Aprovados]]"]
---

# Modelo de Cenário (formato v1, implementado)

Formato YAML ([[ADR-024 Cenários em YAML com JSON Schema]]), compilado para JSON pelo módulo `scenario-model`
(`ScenarioCompiler`), com erros apontando **linha e caminho** (`linha 4, steps[0].insert.pos: Deve ser [x, y, z]`).
O vocabulário vive em `ScenarioFormat.java` (fonte única do validador e do intérprete): esta nota descreve o v1, e o
código tem precedência em caso de divergência.

> **Validação × schema (ADR-024):** a autoridade é o validador em código (`ScenarioCompiler`), que dá linha, caminho e
> sugestão e checa o que um schema não expressa (ids, variáveis de `parameters`, limites). O JSON Schema é **gerado** do
> mesmo `ScenarioFormat` (`ScenarioSchema`) e publicado em `docs/schema/scenario-v1.schema.json` (um teste acusa se ficar
> desatualizado; regrave com `./gradlew :scenario-model:test -Pcraftai.updateSchema=true`), no Resource
> `craftai://scenario-schema` e na ferramenta `scenario_schema`. No VS Code (extensão YAML), associe-o aos cenários com
> `"yaml.schemas": {"<caminho>/scenario-v1.schema.json": "**/src/craftai/scenarios/**/*.yaml"}`.

## Onde ficam
```
<mod>/src/craftai/
├── scenarios/            # um .yaml por cenário (subpastas livres); _drafts/ = rascunhos (não vão para o jogo)
└── manifest.json         # aprovados (ADR-015); gerado por ./gradlew craftaiApprove
```

## Exemplo real (mod de exemplo, `crusher/processing.yaml`)
```yaml
craftai: 1
id: craftai_example:crusher/processing
title: Um minério vira dois pós consumindo exatamente 4000 FE
spec: docs/features/crusher.md
covers: [R1, R2, R10]
arena: { size: [5, 3, 5] }        # y = 0 é o piso (smooth stone); posições relativas à arena
timeout_ticks: 400
setup:
  - set_block: { pos: [2, 1, 2], block: craftai_example:crusher }
steps:
  - energy_insert: { pos: [2, 1, 2], amount: 1000, expect: 1000 }
  - insert: { pos: [2, 1, 2], item: minecraft:raw_iron, count: 1, expect: 1 }
  - wait: 1
  - assert: { block: { pos: [2, 1, 2], properties: { lit: "true" } } }
  - assert_never:
      for_ticks: 190
      that: { inventory: { pos: [2, 1, 2], item: craftai_example:iron_dust } }
  - assert_eventually:
      within_ticks: 20
      that: { inventory: { pos: [2, 1, 2], slot: 1, item: craftai_example:iron_dust, equals: 2 } }
  - assert:
      - { inventory: { pos: [2, 1, 2], slot: 0, empty: true } }
      - { logs: { level: ERROR } }   # nenhum ERROR durante o cenário
```

## Campos de topo
| Campo | Obrigatório | Descrição |
|---|---|---|
| `craftai` | sim | Versão do formato (`1`) |
| `id` | sim | `namespace:caminho` (minúsculas). Vira o id da test instance GameTest |
| `title`, `description`, `tags` | não | Texto livre / rótulos |
| `spec`, `covers` | não | Rastreabilidade com a spec ([[Specs de Feature]]) |
| `arena` | não | `size: [x, y, z]` (máx. 48; padrão 5×4×5) **ou** `structure: ns:caminho` (.nbt em `data/<ns>/structure/`) |
| `timeout_ticks` | não | Limite do cenário (padrão 1200) |
| `setup`, `steps` | `steps` sim | Listas de passos; `setup` roda primeiro, no tick 0 |
| `parameters` | não | Tabela de casos: cada linha vira uma instância `id/<name>`; `${var}` é substituído |

## Passos
| Passo | Campos (obrigatórios em negrito) | Tempo |
|---|---|---|
| `set_block` | **pos**, **block** (aceita estado e NBT: `mod:x[facing=east]{...}`) | instantâneo |
| `fill` | **from**, **to**, **block** | instantâneo |
| `insert` / `extract` | **pos**, **item** (insert), count, side, slot, `expect` (quantidade movida esperada) | instantâneo |
| `energy_insert` / `energy_extract` | **pos**, **amount**, side, `expect` | instantâneo |
| `use` | **pos**, item, count, face, sneak (FakePlayer) | instantâneo |
| `break` | **pos**, item (ferramenta) | instantâneo |
| `gui_open` | **pos**, inventory (`[{item, count?, slot?}]`) — abre o menu do bloco ([[GUIs e Menus]]) | instantâneo |
| `gui_click` | **slot**, mode (`pickup`, `quick_move`, `swap`, `throw`, `pickup_all`, `clone`, `quick_craft`), button | instantâneo |
| `gui_button` | **id**, accepted (bool esperado) | instantâneo |
| `gui_close` | — (`- gui_close:`) | instantâneo |
| `reload` | **pos** — recria o block entity a partir do NBT salvo (descarregar/recarregar o chunk; persistência) | instantâneo |
| `inspector_action` | **pos**, **action**, args (objeto) — ação registrada pelo mod no inspetor ([[ADR-026 Inspetores por IMC sem Dependência]]) | instantâneo |
| `wait` | **ticks** (ou `wait: 5`) | N ticks |
| `assert` | condição ou lista de condições | instantâneo |
| `assert_eventually` | **within_ticks**, **that** | até passar (falha no limite) |
| `assert_never` | **for_ticks**, **that** | N ticks (falha se ocorrer) |
| `stable` | **for_ticks**, **that** | N ticks (falha no primeiro tick em que deixar de valer) |
| `command` | comando (string), executado na origem da arena | instantâneo |
| `screenshot` | name, from, look_at (só no cliente; ignorado no servidor) | — |
| `note` | texto (documentação) | — |

Condições: as famílias de [[Asserções Tipadas]] (`block`, `inventory`, `energy`, `fluid`, `entities`, `nbt`, `logs`, `gui`, `inspector`), com
`equals | min | max | less_than | greater_than` e `not: true`. Na falha, o relatório traz **esperado × obtido**.

## Semântica de tempo
- O tick do cenário acompanha o `gameTime` do mundo (chamadas repetidas no mesmo tick são ignoradas).
- Ao vivo (`scenario_run`): com o jogo congelado, faz step rápido e exato; caso contrário, sprint. A arena só começa quando
  os chunks estão simulando (blocos e entidades).
- GameTest: cada cenário é uma test instance do tipo `craftai:scenario`, ambiente `craftai:default`, estrutura
  `craftai:arena/XxYxZ` gerada em memória; `maxTicks = timeout_ticks + 20`.

## Fora do v1 (planejado)
`environment` (hora/clima/gamerules), `spawn_entity`, `repeat`. (Os passos `gui_*` entraram em 2026-12-17.)
