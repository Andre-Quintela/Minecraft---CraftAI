---
tipo: referencia
verificado_em: 2026-12-16
confiabilidade: comunidade
tags: [craftai, tipo/referencia]
relacionados: ["[[Regressão e CI]]", "[[Topologias de Execução]]"]
---

# CI e Execução Headless

## HeadlessMC
- **Fato:** launcher de linha de comando que roda o cliente sem tela, aplicando patch no LWJGL para não renderizar (flag `-lwjgl`); suporta Fabric, Forge e NeoForge ([GitHub](https://github.com/headlesshq/headlessmc)).
- **Atenção:** com o patch `-lwjgl` não há render; para **screenshots** em CI é preciso render real com Xvfb (e, possivelmente, renderização por software). **Hipótese** a validar na F3.

## MC-Runtime-Test
- **Fato:** GitHub Action que roda o cliente via HeadlessMC com Xvfb, suporta NeoForge e executa `/test runall` ao entrar no mundo; avisa que a descoberta de GameTest no Forge/NeoForge pode exigir ajustes ([Marketplace](https://github.com/marketplace/actions/mc-runtime-test)).

## Uso no CraftAI
- F2: regressão só de servidor → servidor dedicado, sem display.
- F3+: passos de cliente em CI → HeadlessMC/MC-Runtime-Test como referência ou dependência.
