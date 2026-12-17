---
tipo: spec-feature
feature: crusher
mod: craftai_example
status: aceito
cenarios: []
tags: [craftai, tipo/spec]
criado: 2026-12-16
atualizado: 2026-12-17
---

# Feature: Triturador (Crusher)

## Propósito
Transforma minério (ou minério bruto) em pó, dobrando o rendimento, ao custo de energia (FE).

## Comportamento esperado (regras verificáveis)
- **R1 — Processamento:** dado um triturador com um minério válido na entrada e energia suficiente, quando passam
  200 ticks com energia, então a entrada diminui 1 e a saída aumenta **2** pós do metal correspondente.
- **R2 — Consumo:** cada tick de processamento consome exatamente **20 FE** (um ciclo completo = 4000 FE).
- **R3 — Sem energia:** com menos de 20 FE armazenados, o triturador **pausa**: o progresso não avança, não é perdido
  e o bloco fica apagado (`lit=false`). Ao receber energia, continua de onde parou.
- **R4 — Saída cheia:** se a saída não comporta mais 2 pós (mesmo item e `quantidade + 2 ≤ 64`) ou contém outro item,
  o triturador não processa e o progresso volta a 0.
- **R5 — Entrada inválida / vazia:** sem receita para o item de entrada (ou entrada vazia), o progresso volta a 0.
- **R6 — Automação (capability de itens):** só aceita inserção de minérios com receita no slot 0 (entrada);
  só permite extração do slot 1 (saída). Itens inválidos são recusados (inserção retorna 0).
- **R7 — Energia (capability de energia):** aceita até 1000 FE por inserção, capacidade 10 000 FE; **não** permite extração.
- **R8 — Persistência:** itens, energia e progresso são salvos no NBT (`items`, `energy`, `progress`) e restaurados ao recarregar.
- **R9 — Quebra:** ao quebrar o bloco, entrada e saída são derrubadas no mundo; o próprio bloco cai (com picareta).
- **R10 — Estado visual:** `lit=true` enquanto processa (consumindo energia); `lit=false` caso contrário.
- **R11 — GUI:** clique direito com a mão vazia (sem agachar) abre o menu do triturador: slot 0 = entrada, 1 = saída,
  2–37 = inventário do jogador. Shift+clique num minério com receita o leva à entrada; itens sem receita **não** entram
  na entrada (nem por shift+clique nem com o cursor); a saída só permite retirar. O menu sincroniza progresso, ciclo,
  energia e capacidade (data slots 0–3) com o block entity.

## Receitas
| Entrada | Saída |
|---|---|
| `minecraft:raw_iron`, `iron_ore`, `deepslate_iron_ore` | 2× `craftai_example:iron_dust` |
| `minecraft:raw_gold`, `gold_ore`, `deepslate_gold_ore` | 2× `craftai_example:gold_dust` |
| `minecraft:raw_copper`, `copper_ore`, `deepslate_copper_ore` | 2× `craftai_example:copper_dust` |

## Valores de referência
| Parâmetro | Valor | Tolerância |
|---|---|---|
| Duração do ciclo | 200 ticks com energia | exato |
| Consumo | 20 FE/tick | exato |
| Capacidade de energia | 10 000 FE | exato |
| Inserção máx. de energia | 1 000 FE por operação | exato |
| Saída por minério | 2 | exato |

## Comportamentos explicitamente intencionais
- Ao ficar **sem energia** o progresso é **mantido** (R3), mas ao ficar **sem entrada ou com saída cheia** ele é **zerado** (R4/R5).
- Com 63 pós na saída o triturador para, embora caiba 1: ele exige espaço para a saída completa (R4).
- O gerador criativo empurra 1000 FE/tick para cada vizinho e tem energia infinita (bloco de teste, sem drop).
- No tick em que o triturador é colocado ao lado do gerador, a ordem de tick pode fazer o primeiro tick não ter energia
  (o ciclo completa após 201 ticks de jogo). Testes devem medir o ciclo a partir de energia disponível.

## Bugs plantáveis (para validar o CraftAI)
Ativados por `-Dcraftai_example.bugs=<lista>` (no MCP: `instance_start` com
`systemProperties: {"craftai_example.bugs": "single_output"}`). Nunca ativos por padrão.

| Flag | Efeito | Regra violada |
|---|---|---|
| `single_output` | 1 pó por minério | R1 |
| `free_energy` | processa sem consumir energia | R2, R3 |
| `progress_not_saved` | progresso não vai para o NBT | R8 |
| `void_overflow` | ignora saída cheia e destrói o excedente | R4 |
| `fast_processing` | ciclo de 100 ticks | R1 |
| `gui_accepts_any` | a GUI aceita qualquer item na entrada | R11 |
| `no_tick` | o block entity não tica (nunca processa) | R1, R10 |

## Fora do escopo
- Tela desenhada (pixels) da GUI: R11 cobre o menu (lógica); a aparência fica para screenshot/golden image (F4).
- Upgrades de velocidade, receitas por datapack, saídas secundárias.

## Cenários vinculados
Em `example-mod/src/craftai/scenarios/crusher/` (rodam com `./gradlew :example-mod:craftaiTest`):

| Cenário | Regras | Bugs plantados que derruba |
|---|---|---|
| `processing.yaml` | R1, R2, R10 | `single_output`, `free_energy`, `fast_processing`, `no_tick` |
| `no_energy.yaml` | R3 | `single_output`, `free_energy`, `progress_not_saved` |
| `output_full.yaml` | R4 | `void_overflow`, `progress_not_saved` |
| `automation.yaml` | R6, R7 | `single_output` |
| `recipes.yaml` (3 instâncias) | R1 | `single_output`, `no_tick` |
| `break_drops.yaml` | R9 | — |
| `input_empty.yaml` | R5 | — |
| `gui.yaml` | R11 | `gui_accepts_any` |
| `persistence.yaml` | R8 | `progress_not_saved` |
| `inspector.yaml` | R1, R3 (pelo inspetor do mod) | `single_output`, `free_energy`, `no_tick` |

R8 é coberta pelo passo `reload`, que recria o block entity a partir do NBT salvo (equivale a descarregar e recarregar
o chunk, sem reiniciar o jogo).
Validação exploratória via MCP em 2026-12-16 (R1–R7, R9 confirmadas).
