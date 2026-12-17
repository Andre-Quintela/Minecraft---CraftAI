---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-012 Cenários Declarativos sobre GameTest Nativo]]", "[[Runner de Cenários]]", "[[GameTest e Testframeworks]]"]
---

# Integração com GameTest Nativo

## Mecanismo proposto
```mermaid
flowchart LR
    Y[cenário .yaml] -->|plugin/runner gera| TI[test_instance JSON]
    Y -->|environment| TE[test_environment JSON]
    TI -->|function| F[craftai:interpreter<br/>função registrada]
    TI -->|structure| S[arena .nbt ou vazia]
    F -->|lê o cenário pelo id| Y
    F -->|executa sobre| H[GameTestHelper]
```

1. O runner registra **uma função de teste genérica** (`craftai:interpreter`).
2. Para cada cenário aprovado, um `test_instance` é gerado (em tempo de build pelo [[Plugin Gradle]] ou em tempo de carga por um datapack dinâmico — **a decidir no spike**) apontando para essa função, com o id do cenário como parâmetro.
3. O ambiente do cenário vira um `test_environment`.
4. O comando `/test` e o servidor de GameTest executam tudo sem saber que é CraftAI.

## Fatos e hipóteses
- **Fato:** `test_instance` e `test_environment` são registries de datapack desde 25w03a; schema mudou em 25w04a e 25w44a ([docs NeoForge](https://docs.neoforged.net/docs/misc/gametest)).
- **Hipótese:** é possível parametrizar a função por instância (passar o id do cenário). Se não for, gerar uma função registrada por cenário em tempo de carga.
- **Hipótese:** passos de cliente podem ser coordenados com um GameTest de servidor rodando em servidor integrado (F1/F3); em servidor dedicado, cenários com passos de cliente são pulados ou exigem a topologia de cliente headless.

## Spike da F2 (critério de saída) — concluído em 2026-12-16
- [x] Um cenário YAML executado via `/test` e via servidor de GameTest em 26.1.
- [x] Falha de asserção reportada com esperado × obtido.
- [x] Teste parametrizado gerando N instâncias.

## Resultado do spike (como ficou implementado)
As hipóteses foram resolvidas de um jeito mais simples que o desenho original: **sem datapack e sem função genérica**.
- **Tipo de test instance próprio:** a ponte registra `craftai:scenario` em `Registries.TEST_INSTANCE_TYPE`
  (`ScenarioTestInstance extends GameTestInstance`, codec com o JSON do cenário + `TestData`). A parametrização por
  instância vem de graça: cada instância carrega o próprio cenário.
- **Registro em tempo de carga:** no `RegisterGameTestsEvent` (barramento do mod), a ponte lê os JSON compilados pelo
  [[Plugin Gradle]] (`-Dcraftai.scenarios=<dir>`), registra o ambiente `craftai:default` e uma instância por cenário.
- **Arenas sem .nbt:** `craftai:arena/XxYxZ` é criada em memória (`StructureTemplateManager.getOrCreate` + `load` de um
  `CompoundTag`), com piso de smooth stone. Cenários com `arena.structure` usam a .nbt do mod.
- **Execução:** `onEachTick` chama o mesmo intérprete do modo ao vivo (`ScenarioExecution`); `succeed()`/`fail(Component)`
  com a mensagem esperado × obtido.
- **Gatilhos:** `GameTestHooks.isGametestEnabled` exige `-Dneoforge.enableGameTest=true` (o plugin injeta) ou o servidor de
  GameTest. O servidor de GameTest grava JUnit com `--report <arquivo>` (o diretório precisa existir) e sai com código ≠ 0
  se algum teste obrigatório falhar.
- **Evidência:** 8 instâncias do triturador passam em ~1 s; cada um dos 5 bugs plantados derruba ao menos um cenário.
- **Hipótese de cliente:** continua em aberto (passos `screenshot` são ignorados no servidor).
