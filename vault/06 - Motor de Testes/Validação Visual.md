---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-009 Validação Visual Combinada por Modo]]", "[[EP-07 Ponte Cliente Mínima e Screenshot]]", "[[EP-18 Golden Images]]"]
---

# Validação Visual

Decisão em [[ADR-009 Validação Visual Combinada por Modo]].

## Camadas
| Camada | O que verifica | Determinística | Modo | Fase |
|---|---|---|---|---|
| Introspecção | Blockstate, modelo resolvido, textura/sprite atribuído, render type | ✅ | Ambos | F1 |
| Screenshot + visão do LLM | "Parece certo?" (textura faltando, cor errada, modelo torto) | ❌ | Exploração | F1 |
| Golden image | Diferença perceptual dentro de tolerância | ✅ (em ambiente controlado) | Regressão | F4 |

## Cena de captura padronizada (F4)
- Câmera definida por alvo, distância, ângulos e FOV.
- Hora 6000, sem clima, sem partículas aleatórias, HUD oculto.
- Resolução, configurações gráficas e pacote de recursos fixos.
- Fundo neutro (arena de captura).
- Golden images versionadas **por ambiente** (por exemplo, `linux-ci`), para evitar diferenças entre GPUs (R-03).

## Screenshot para o agente (F1)
- A ferramenta devolve o caminho do arquivo e, se pedido, a imagem inline (custo de tokens, RNF-07).
- O agente deve descrever o que vê e diferenciar observação de hipótese.
