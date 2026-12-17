---
tipo: referencia
verificado_em: 2026-12-16
confiabilidade: oficial
tags: [craftai, tipo/referencia]
relacionados: ["[[Panorama de Soluções Existentes]]", "[[Ciclo Agêntico e Responsabilidades]]"]
---

# Agentes de IA em Jogos

## Voyager (MineDojo)
- **Fato:** agente "lifelong learning" movido a LLM para Minecraft; três partes: currículo automático, **biblioteca de habilidades** e prompting iterativo com feedback do ambiente; usa Mineflayer; MC 1.19 com mods Fabric ([arXiv](https://arxiv.org/abs/2305.16291), [GitHub](https://github.com/MineDojo/Voyager)).
- **Lição para o CraftAI:** o ciclo "executar → observar erro → corrigir código → reexecutar" do Voyager é análogo ao nosso ciclo de correção; a **biblioteca de habilidades** inspira a reutilização de cenários e arenas como blocos de construção.

## MineDojo
- **Fato:** framework open source de IA em Minecraft usado como benchmark pelo Voyager ([arXiv](https://arxiv.org/abs/2305.16291)).

## Mindcraft
- **Hipótese (não verificada nesta pesquisa):** projeto de agentes LLM sobre Mineflayer para gameplay colaborativo. Mesma limitação dos bots via protocolo para modded.

## Conclusão
A pesquisa sobre agentes em jogos foca em **jogar**; o CraftAI foca em **verificar software** (mods). O que se aproveita é o padrão de feedback do ambiente e a reutilização de habilidades, não a arquitetura.
