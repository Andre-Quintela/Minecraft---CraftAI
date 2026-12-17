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

## Convenções
- Arena padrão com chão de pedra lisa e margem de 1 bloco.
- Nome: `<modid>:arenas/<feature>_<variação>`.
- Arenas não dependem de terreno gerado (mundo void ou superflat).
