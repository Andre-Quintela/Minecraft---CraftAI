---
tipo: pesquisa
status: aceito
tags: [craftai, tipo/pesquisa]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Posicionamento e Diferenciais]]", "[[Fontes]]"]
---

# Panorama de Soluções Existentes

Pesquisa feita em 2026-12-16. Detalhes por categoria:

| Categoria | Nota | Conclusão |
|---|---|---|
| MCPs para Minecraft | [[MCPs para Minecraft]] | Muitos; todos embutidos no jogo ou bots; nenhum faz QA |
| Frameworks de teste | [[GameTest e Testframeworks]] | Base sólida (GameTest); NeoForge sem client gametest documentado |
| CI e headless | [[CI e Execução Headless]] | HeadlessMC e MC-Runtime-Test resolvem cliente em CI |
| Agentes de IA em jogos | [[Agentes de IA em Jogos]] | Foco em gameplay, não em QA de mods |

## O que aproveitar
- GameTest nativo como executor ([[ADR-012 Cenários Declarativos sobre GameTest Nativo]]).
- Client gametest do Fabric como **referência de design** para a ponte cliente.
- PackTest como referência de testes declarativos.
- HeadlessMC para cliente em CI.
- Catálogos de ferramentas dos MCPs existentes como referência de cobertura.
- SDK MCP oficial em Java.

## O que falta no mercado (oportunidade)
Ligar exploração por agente → testes de regressão determinísticos → evidências → CI, com travas de autonomia. Ver [[Posicionamento e Diferenciais]].
