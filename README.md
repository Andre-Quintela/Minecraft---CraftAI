# CraftAI *(nome provisório)*

**Framework open source de QA automatizado para mods NeoForge, operado por agentes de IA via MCP.**

O agente (ex.: Claude Code) sobe uma instância real do Minecraft com o seu mod, explora o mundo com ferramentas
tipadas (colocar blocos, inserir itens, ler capabilities, controlar o tempo), valida o comportamento contra a spec da
feature e, na fase F2, transforma o que validou em **testes de regressão determinísticos** (GameTest nativo),
executáveis sem IA, inclusive em CI.

> Status: **F1 em andamento** — ciclo de vida de instâncias, primitivas de mundo, inspeção e controle de tempo
> funcionando no servidor dedicado. Veja o [roadmap](vault/09%20-%20Roadmap/Roadmap.md).

Plataforma: Minecraft / NeoForge **26.1.x**, Java 25.

## Como funciona
```
Agente de IA ──MCP (stdio)──▶ Servidor MCP CraftAI ──Gradle──▶ runCraftaiServer / runCraftaiClient
                                    ▲                                   │
                                    └──── JSON-RPC sobre WebSocket ◀────┘ ponte (mod só de dev, loopback + token)
```
- **`mcp-server/`** — servidor MCP (Java, SDK MCP oficial). Lança e controla as instâncias, audita chamadas.
- **`bridge/`** — mod-ponte injetado só nas runs do CraftAI; executa as operações na server thread.
- **`gradle-plugin/`** — plugin `dev.craftai`: adiciona a ponte e as runs `craftaiServer`/`craftaiClient` ao seu mod.
- **`protocol/`** — protocolo ponte↔MCP (JSON-RPC 2.0).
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

## Ferramentas MCP disponíveis
| Grupo | Ferramentas |
|---|---|
| Instâncias | `instance_start` (client/server, `systemProperties`, `resetWorld`), `instance_status`, `instance_stop`, `instance_restart`, `instance_logs` |
| Mundo | `world_get_blocks`, `world_set_blocks`, `world_get_entities` |
| Inspeção | `inspect` (blockstate + capabilities de itens/energia/fluidos + NBT) |
| Capabilities | `inventory_insert`, `inventory_extract`, `energy_insert`, `energy_extract` |
| Tempo | `time_control` (freeze/unfreeze/step/sprint/rate/query), `wait_ticks` (exato e rápido) |
| Outros | `command_run` (só em mundo de teste), `batch_execute` |

Segurança: a ponte só ativa em desenvolvimento, aceita apenas conexão loopback com token, e o servidor de teste usa um
mundo plano efêmero em `run/craftai/` (ver `vault/08 - Segurança/`).

## Licença
[MIT](LICENSE)
