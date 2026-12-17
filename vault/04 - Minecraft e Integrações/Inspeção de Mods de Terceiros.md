---
tipo: integracao
status: aceito
tags: [craftai, tipo/integracao]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[EP-19 API Pública de Inspetores]]", "[[Descoberta e Ferramentas Dinâmicas]]"]
---

# Inspeção de Mods de Terceiros

Como o CraftAI entende máquinas que ele não conhece.

## Três níveis de inspeção
| Nível | Fonte | Cobertura | Esforço do autor do mod |
|---|---|---|---|
| 1. **Capabilities** | Capabilities padrão do NeoForge (itens, energia, fluidos), por lado | Quase todo mod moderno | Nenhum |
| 2. **NBT/dados do block entity** | Serialização do block entity | Tudo, mas cru e instável | Nenhum |
| 3. **Inspetores semânticos** | API do CraftAI: o mod registra campos nomeados ("progress", "recipe") e ações ("start", "setMode") | Exato e estável | Baixo (opcional) |

## API de inspetores
**Implementada por IMC, sem dependência de compilação** ([[ADR-026 Inspetores por IMC sem Dependência]], aceito); guia
para autores em `docs/inspetores.md`. O esboço original, mantido abaixo por histórico, previa uma API Java:

### Esboço original (substituído pelo contrato IMC)
```java
// Conceitual — não é contrato final
CraftAIInspectors.register(MyBlockEntities.CRUSHER, be -> Inspection.builder()
    .field("progress", be.getProgress())
    .field("maxProgress", 200)
    .field("energy", be.getEnergyStored())
    .build());
```
- Dependência **opcional** (o mod funciona sem o CraftAI instalado).
- Durante o MVP, o [[Mod de Exemplo]] usa uma versão interna da API para validar o desenho antes de estabilizá-la (RNF-09).

## Limitações
- O NBT muda entre versões de um mod; asserções sobre NBT cru são frágeis e o resumo deve avisar isso.
- Estado que só existe no cliente (animações) não é coberto pelos níveis 1 a 3.
