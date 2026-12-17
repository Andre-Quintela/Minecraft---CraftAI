---
tipo: adr
id: ADR-025
status: aceito
decisoes_origem: [D42]
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Arenas e Structure Templates]]", "[[Da Exploração ao Teste]]"]
---

# ADR-025 — Captura de arena a partir da sessão exploratória

## Status
Aceito (2026-12-16), aprovado pelo usuário após a entrevista.

## Contexto
Na exploração, o agente monta uma configuração (máquina, cabos, baús). Para virar teste, essa montagem precisa ser reproduzível.

## Decisão
Estratégia **mista**, escolhida automaticamente pelo gravador:
- Se a montagem foi feita só com primitivas registradas e tem poucos blocos (limite configurável, por exemplo 32), gerar **passos declarativos** (diff legível).
- Caso contrário, salvar a região como **structure template (.nbt)** com o NBT dos block entities, referenciado pelo cenário.

## Resultado da implementação (2026-12-16)
- NBT de block entities de outros mods: no modo passos vai como SNBT dentro de `set_block` (revisável no diff); no modo
  estrutura, a resposta lista block entities e chaves de NBT como resumo para o PR.
- Limite de região: 48 em cada eixo (o mesmo da arena). Detalhes em [[Arenas e Structure Templates]].

## Pontos a validar na implementação
- Como representar o estado inicial de block entities de outros mods (NBT bruto) de forma revisável.
- Limite de tamanho de região capturável.
