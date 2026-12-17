---
tipo: componente
componente: example-mod
linguagem: Java 25 (mod NeoForge)
fase_introducao: F0
status: aceito
tags: [craftai, tipo/componente, componente/exemplo]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-021 Mod de Exemplo como Piloto]]", "[[EP-04 Mod de Exemplo]]", "[[Casos de Uso]]"]
---

# Mod de Exemplo

Mod sandbox mantido no repositório do CraftAI. Serve de **piloto**, **demo** e **teste de integração** do framework.

## Conteúdo de referência (proposta)
| Elemento | Exercita | Fase |
|---|---|---|
| **Triturador** (1 minério → 2 pós, 200 ticks, consome energia) | Capabilities de itens e energia, progresso, tempo | F0/F1 |
| **Gerador** simples | Produção e transferência de energia | F1 |
| **Tanque** de fluidos | Capability de fluido | F1 |
| **Bloco com estados visuais** (ligado/desligado, orientação) | Blockstate, modelo, screenshot | F1 |
| **GUI da máquina** com barra de progresso | Menu semântico, sincronização | F3 |
| **Bugs plantáveis** (feature flags que introduzem bugs conhecidos) | Validar que o CraftAI detecta falhas reais | F2 |

## Specs
Cada máquina tem uma spec em `docs/features/` ([[Specs de Feature]]), usada como exemplo canônico.
