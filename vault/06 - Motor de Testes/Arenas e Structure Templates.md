---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-012 Cenários Declarativos sobre GameTest Nativo]]", "[[ADR-025 Captura de Arena a partir da Exploração]]"]
---

# Arenas e Structure Templates

Uma **arena** é a região isolada onde um cenário roda (a área de um GameTest).

## Duas formas de montar (D22)
| Forma | Quando | Vantagem | Desvantagem |
|---|---|---|---|
| Passos declarativos (`setup`) | Poucos blocos; montagem simples | Diff legível em PR | Verboso para montagens grandes |
| Structure template (.nbt) | Montagens complexas, NBT de block entities | Captura fiel | Binário; revisão difícil |

## Captura a partir da exploração
Estratégia mista decidida em [[ADR-025 Captura de Arena a partir da Exploração]]. Para tornar o .nbt revisável, o CraftAI gera junto um **resumo textual** da estrutura (lista de blocos e block entities) que aparece no PR.

## Implementação (2026-12-16): `arena_capture`
- Até `maxStepBlocks` (padrão 32) blocos → passos `set_block` com estado e NBT (componentes vazios omitidos); acima → .nbt.
- A camada inferior da região, se for inteira de um único bloco (ex.: a grama do mundo de teste em y = -60), vira o
  **piso** da arena e não gera passos.
- As .nbt ficam em `src/craftai/structures/<ns>/<caminho>.nbt` (**fora do jar do mod**); a ponte as pré-carrega em todo
  início de servidor (`-Dcraftai.structures`, injetado pelo plugin), e a captura já registra a estrutura na instância
  viva, sem reinício. O hash da .nbt entra no manifesto de aprovados.
- Resumo textual: contagem por bloco e lista de block entities com as chaves de NBT, na resposta da ferramenta.
- Validado: estrutura capturada usada ao vivo, após reinício e no servidor de GameTest.

## Convenções
- Arena padrão com chão de pedra lisa e margem de 1 bloco.
- Nome: `<modid>:arenas/<feature>_<variação>`.
- Arenas não dependem de terreno gerado (mundo void ou superflat).
