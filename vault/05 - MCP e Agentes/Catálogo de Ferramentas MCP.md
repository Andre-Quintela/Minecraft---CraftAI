---
tipo: mcp
status: proposto
tags: [craftai, tipo/mcp, componente/mcp]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[ADR-010 Granularidade de Ferramentas e Comandos]]", "[[Resources MCP]]", "[[Servidor MCP]]"]
---

# Catálogo de Ferramentas MCP

Catálogo **proposto** (nomes e parâmetros finais definidos na implementação).

> **Estado da implementação (2026-12-16):** implementadas `instance_start` (com `systemProperties` e `resetWorld`),
> `instance_status`, `instance_stop`, `instance_restart`, `instance_logs`, `world_open`, `client_state`,
> `world_get_blocks`, `world_set_blocks`, `world_get_entities`, `inspect`, `inventory_insert`, `inventory_extract`,
> `energy_insert`, `energy_extract`, `command_run`, `time_control`, `wait_ticks`, `player_use`, `player_break`,
> `gui_open`, `gui_state`, `gui_click`, `gui_button`, `gui_close` (GUI semântica, [[GUIs e Menus]]), `block_reload` (persistência), `inspector_action` (ações do inspetor do mod, [[ADR-026 Inspetores por IMC sem Dependência]]),
> `screenshot`, `batch_execute`, `wait_until`, `check_conditions`, `events_poll`, `snapshot_region`, `snapshot_diff`,
> `scenario_validate`, `scenario_run`, `scenario_list` (as três de cenário mostram o estado de aprovação, ADR-015),
> `recording_start`, `recording_stop`, `recording_to_draft` (exploração → rascunho de cenário), `arena_capture`, `spec_coverage`, `scenario_schema`, `guide`.
> Renomeações: `fake_player_use` → `player_use`; leituras `inventory_read`/`energy_read`/`fluid_read` ficam cobertas por
> `inspect`. `scenario_run` roda na instância persistente, numa arena reservada e limpa (instância efêmera: pendente). Princípios: ferramentas atômicas + lotes e cenários ([[ADR-010 Granularidade de Ferramentas e Comandos]]); respostas compactas (RNF-07).

## Instâncias
| Ferramenta | Descrição | Fase |
|---|---|---|
| `instance_start` | Inicia instância (`persistent-client` \| `ephemeral-server`); devolve erro de compilação se houver | F0 |
| `instance_status` | Estado, versões, mundo carregado, último crash | F0 |
| `instance_stop` / `instance_restart` | Encerra ou reinicia | F0 |
| `instance_reload` | Hot-swap / `/reload`; informa se exige reinício | F1 |
| `world_open` / `world_close` | Abre ou cria mundo de teste (seed, preset) | F1 |

## Mundo e inspeção
| Ferramenta | Descrição | Fase |
|---|---|---|
| `world_get_blocks` | Blocos/blockstates/dados de block entity numa posição ou região (paginado) | F1 |
| `world_set_blocks` | Coloca, remove ou preenche blocos | F1 |
| `world_get_entities` | Entidades por região/tipo | F1 |
| `inventory_read` / `inventory_insert` / `inventory_extract` | Itens via capability, por lado | F1 |
| `energy_read` / `fluid_read` (+ insert/extract) | Energia e fluidos via capability | F1 |
| `inspect` | Visão consolidada de um bloco (capabilities + inspetor + NBT resumido) | F1 |
| `command_run` | Comando de jogo (só em mundo de teste) | F1 |
| `batch_execute` | Lista de ações numa chamada | F1 |

## Jogador e tempo
| Ferramenta | Descrição | Fase |
|---|---|---|
| `fake_player_use` | FakePlayer usa item em bloco/entidade/ar | F1 |
| `client_player_move` / `client_look_at` | Jogador do cliente | F1 |
| `time_control` | `freeze` \| `unfreeze` \| `step n` \| `sprint n` | F1 |
| `wait_until` | Condição tipada com limite de ticks | F1 |
| `gui_open` / `gui_read` / `gui_click` / `gui_button` / `gui_close` | GUI semântica | F3 |

## Observação
| Ferramenta | Descrição | Fase |
|---|---|---|
| `logs_query` | Logs filtrados por nível, logger, regex, intervalo | F1 |
| `events_poll` | Eventos acumulados desde o último poll (exceções, mudanças na região observada) | F1 |
| `screenshot` | Câmera posicionada; devolve caminho e, opcionalmente, a imagem | F1 |
| `snapshot_region` / `snapshot_diff` | Captura e compara o estado de uma região | F1 |

## Testes
| Ferramenta | Descrição | Fase |
|---|---|---|
| `scenario_validate` | Valida contra o schema | F2 |
| `scenario_run` | Executa cenário (na persistente ou em efêmera) | F2 |
| `suite_run` | Executa a suíte de aprovados | F2 |
| `recording_start` / `recording_stop` / `recording_to_draft` | Gravação da exploração → rascunho | F2 |
| `arena_capture` | Salva região como structure template | F2 |
| `approval_status` | Lista rascunhos, aprovados e modificados (aprovar **não** é uma ferramenta MCP) | F2 |
| `report_get` | Resumo de uma execução | F1 |

> **Intencionalmente ausentes:** execução de código arbitrário; aprovar testes; editar código-fonte ([[ADR-014 CraftAI Não Altera Código-fonte]], [[ADR-015 Trava de Testes Aprovados]]).
