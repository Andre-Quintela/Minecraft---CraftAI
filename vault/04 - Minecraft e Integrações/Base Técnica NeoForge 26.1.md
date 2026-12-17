---
tipo: integracao
status: aceito
tags: [craftai, tipo/integracao]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-002 Alvo NeoForge 26.1]]", "[[GameTest e Testframeworks]]"]
---

# Base Técnica: NeoForge 26.1

## Fatos (com fonte)
| Fato | Fonte |
|---|---|
| Versionamento por ano; NeoForge `26.1.x.y` = MC 26.1.x + build y | [NeoForge 26.1](https://neoforged.net/news/26.1release/) |
| MC 26.1 exige Java 25; Gradle 9.1+ | [NeoForge 26.1](https://neoforged.net/news/26.1release/) |
| MC 26.1 é distribuído sem ofuscação e com nomes de parâmetros | [Fabric docs](https://docs.fabricmc.net/develop/porting/mappings/) |
| GameTest baseado em registry (`test_instance`, `test_environment`) desde 25w03a | [docs NeoForge](https://docs.neoforged.net/docs/misc/gametest) |
| O NeoForge tem testframework próprio (`:tests:runClient`, `runGameTestServer`) | [DeepWiki NeoForge](https://deepwiki.com/neoforged/NeoForge/2.4-test-framework) |
| MC 26.3 lançado em 15/09/2026; NeoForge 26.3 em beta na data da pesquisa | [Fabric 26.3](https://fabricmc.net/2026/09/15/263.html) |
| Comando `/tick` com `freeze`, `step`, `sprint` | Conhecimento do jogo (desde 1.20.3) |

## APIs do NeoForge que o CraftAI usa
- **GameTest** (vanilla + extensões NeoForge): base da regressão ([[Integração com GameTest Nativo]]).
- **Capabilities** (blocos/entidades/itens): inspeção genérica de itens, energia e fluidos ([[Inspeção de Mods de Terceiros]]).
- **FakePlayer**: jogador simulado do lado servidor ([[Jogador Simulado]]).
- **Event bus**: logs, exceções, mudanças de bloco, ticks.
- **Menus (`AbstractContainerMenu`)**: GUI semântica ([[GUIs e Menus]]).
- **ModDevGradle**: runs de cliente, servidor e gametest ([[Plugin Gradle]]).

## Hipóteses a verificar no código-fonte da 26.1 (não só na documentação)
- [ ] Schema atual de `test_instance`/`test_environment` e como registrar uma função genérica parametrizada por instância.
- [ ] Se o executor de GameTest respeita `/tick freeze` ou tem relógio próprio (R-02).
- [ ] API de screenshot do cliente e como aguardar a compilação de chunks.
- [ ] Ganchos do NeoForge para hot-swap/reload de recursos e dados.
