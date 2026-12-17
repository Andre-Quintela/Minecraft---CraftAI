---
tipo: referencia
verificado_em: 2026-12-16
confiabilidade: oficial
tags: [craftai, tipo/referencia]
relacionados: ["[[Integração com GameTest Nativo]]", "[[Base Técnica NeoForge 26.1]]"]
---

# GameTest e Testframeworks

## GameTest vanilla (registry-based)
- **Fato:** snapshot 25w03a (1.21.5) adicionou definições de `test_instance` em datapacks; ambientes em `data/<ns>/test_environment/`; ambiente padrão `minecraft:default`. Schema alterado em 25w04a e 25w44a. Entry point `net.minecraft.gametest.Main` roda todos os testes e encerra. ([docs NeoForge](https://docs.neoforged.net/docs/misc/gametest), [Minecraft 25w03a](https://www.minecraft.net/pt-br/article/minecraft-snapshot-25w03a))

## NeoForge
- **Fato:** testframework próprio para testes de integração; `:tests:runClient` e `:tests:runGameTestServer`; alguns testes de cliente são manuais ([DeepWiki](https://deepwiki.com/neoforged/NeoForge/2.4-test-framework)).
- **Fato (versões anteriores):** `RegisterGameTestsEvent` no mod bus para registrar classes/métodos de teste ([Javadoc 1.21.x](https://nekoyue.github.io/ForgeJavaDocs-NG/javadoc/1.21.x-neoforge/net/neoforged/neoforge/event/RegisterGameTestsEvent.html)). **Hipótese:** mudou com o modelo registry-based; verificar na 26.1.
- **Hipótese:** não há API de client gametest com screenshot equivalente à do Fabric (não encontrada na pesquisa).

## Fabric
- **Fato:** client gametest com `ClientGameTestContext` e entrypoint `fabric-client-gametest` na Fabric API para 26.1 ([Javadoc](https://maven.fabricmc.net/docs/fabric-api-0.144.3+26.1/allclasses-index.html)). Referência de design para a [[Ponte Cliente]].

## PackTest
- **Fato:** testes de jogo escritos em datapack com `.mcfunction` ([GitHub](https://github.com/misode/packtest)). Referência de testes declarativos.
