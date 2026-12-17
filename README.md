# CraftAI *(nome provisório)*

**Framework open source de QA automatizado para mods NeoForge, operado por agentes de IA via MCP.**

O agente (ex.: Claude Code) sobe uma instância real do Minecraft com o seu mod, explora o mundo com ferramentas
tipadas (colocar blocos, inserir itens, ler capabilities, controlar o tempo), valida o comportamento contra a spec da
feature e transforma o que validou em **testes de regressão determinísticos** (cenários YAML que viram GameTests
nativos), executáveis sem IA, inclusive em CI.

> Status: **F1 concluída no essencial, F2 em andamento.** Exploração ao vivo (servidor e cliente com screenshot), cenários
> YAML executados ao vivo e como GameTest nativo, manifesto de aprovados e regressão em CI funcionando. Da F3, já
> entregues o relatório HTML e a GUI semântica no servidor (menus operados por slot, também em cenários).
> Veja o [roadmap](vault/09%20-%20Roadmap/Roadmap.md).

Plataforma: Minecraft / NeoForge **26.1.x**, Java 25.

## Como funciona
```
Agente de IA ──MCP (stdio)──▶ Servidor MCP CraftAI ──Gradle──▶ runCraftaiServer / runCraftaiClient
                                    ▲                                   │
                                    └──── JSON-RPC sobre WebSocket ◀────┘ ponte (mod só de dev, loopback + token)
```
- **`mcp-server/`** — servidor MCP (Java, SDK MCP oficial). Lança e controla as instâncias, audita chamadas.
- **`bridge/`** — mod-ponte injetado só nas runs do CraftAI; executa as operações na server thread.
- **`gradle-plugin/`** — plugin `dev.craftai`: adiciona a ponte, as runs `craftaiServer`/`craftaiClient`/`craftaiGameTest` e as
  tasks `craftaiTest`/`craftaiApprove` ao seu mod.
- **`protocol/`** — protocolo ponte↔MCP (JSON-RPC 2.0).
- **`scenario-model/`** — formato de cenário v1 (YAML → JSON validado, erros com linha) e manifesto de aprovados.
- **`example-mod/`** — mod piloto com a máquina de referência ([Triturador](docs/features/crusher.md)) e bugs plantáveis.
- **`vault/`** — documentação de engenharia (Obsidian): visão, requisitos, arquitetura, ADRs, backlog.

## Início rápido (Claude Code, neste repositório)
```bash
./gradlew :mcp-server:fatJar        # gera mcp-server/build/libs/craftai-mcp.jar
```
O arquivo [`.mcp.json`](.mcp.json) já registra o servidor `craftai` apontando para o mod de exemplo. Abra o Claude Code na
raiz do repositório, aprove o servidor MCP e peça, por exemplo:

> "Suba um servidor, monte um triturador ao lado de um gerador criativo, coloque 3 minérios de ferro e verifique a spec R1."

Para o seu mod: aplique o plugin (`id 'dev.craftai'`) junto do ModDevGradle e aponte `--project-dir`/`--module` para o seu projeto.

## Usando num mod seu

Em outro repositório: `./gradlew craftaiInstallLocal` aqui; no mod, plugin `dev.craftai` e `./gradlew craftaiInit`. Passo a passo em
[docs/instalacao.md](docs/instalacao.md).

## Da exploração à regressão
1. **Spec:** `docs/features/<feature>.md` com regras numeradas (R1, R2…).
2. **Cenários:** `src/craftai/scenarios/**/*.yaml` ([formato v1](vault/06%20-%20Motor%20de%20Testes/Modelo%20de%20Cen%C3%A1rio.md));
   o agente valida (`scenario_validate`) e executa ao vivo (`scenario_run`) até passar. Rascunhos ficam em `_drafts/`.
3. **Aprovação (humana):** `./gradlew craftaiApprove --scenario <id>` grava o hash em `src/craftai/manifest.json`.
   `--list` mostra o estado. O agente não tem ferramenta de aprovação (ADR-015).
4. **Regressão sem IA:** `./gradlew craftaiTest` roda os aprovados num servidor GameTest headless, gera
   `build/craftai/gametest/junit.xml` + `report.html` (passo que falhou, esperado × obtido, logs e estado da arena) e
   falha se algum cenário falhar **ou** se um aprovado foi alterado ("teste modificado").
   `-Pcraftai.includeUnapproved=true` inclui os não aprovados; `-Pcraftai.tests=meumod:crusher/*` filtra por id e
   `-Pcraftai.tags=gui,!lento` por tags;
   `-Pcraftai.repeat=20` repete cada cenário (o relatório mostra a taxa de falha por cenário e acusa instáveis).
   Cada execução fica registrada em `build/craftai/runs/<run-id>/` (`run.json` com versões, commit, parâmetros e
   falhas + os cenários usados); `-Pcraftai.replay=<run-id>` reexecuta com os mesmos cenários e parâmetros.

## Ferramentas MCP disponíveis
| Grupo | Ferramentas |
|---|---|
| Instâncias | `instance_start` (client/server, `systemProperties`, `resetWorld`), `instance_status`, `instance_stop`, `instance_restart`, `instance_logs` |
| Mundo | `world_get_blocks`, `world_set_blocks`, `world_get_entities` |
| Inspeção | `inspect` (blockstate + capabilities de itens/energia/fluidos + NBT + campos do inspetor do mod), `inspector_action` (ações registradas pelo mod; ver [docs/inspetores.md](docs/inspetores.md)) |
| Capabilities | `inventory_insert`, `inventory_extract`, `energy_insert`, `energy_extract` |
| Jogador | `player_use`, `player_break` (FakePlayer, com item/ferramenta na mão) |
| Persistência | `block_reload` (recria o block entity a partir do NBT salvo; passo `reload` nos cenários) |
| GUI | `gui_open`, `gui_state`, `gui_click`, `gui_button`, `gui_close` (slots, cursor, data slots; `as: player` abre a tela real no cliente e confere a sincronização) |
| Tempo | `time_control` (freeze/unfreeze/step/sprint/rate/query), `wait_ticks` (exato e rápido), `wait_until` (condições tipadas) |
| Verificação | `check_conditions` (esperado × obtido), `events_poll` (logs/exceções), `snapshot_region`, `snapshot_diff` |
| Cliente | `world_open`, `client_state`, `screenshot` (imagem inline) |
| Cenários | `scenario_validate`, `scenario_run`, `scenario_list` (com estado de aprovação) |
| Gravação | `recording_start`, `recording_stop`, `recording_to_draft` (exploração gravada → rascunho de cenário), `arena_capture` (montagem → passos ou .nbt) |
| Specs | `spec_coverage` (regras sem cenário), `guide`; `scenario_schema`; Resources `craftai://specs`, `craftai://scenarios`, `craftai://scenario-schema`, `craftai://guide` |
| Outros | `command_run` (só em mundo de teste), `batch_execute` |

Segurança: a ponte só ativa em desenvolvimento, aceita apenas conexão loopback com token, e o servidor de teste usa um
mundo plano efêmero em `run/craftai/` (ver `vault/08 - Segurança/`).

## Licença
[MIT](LICENSE)
