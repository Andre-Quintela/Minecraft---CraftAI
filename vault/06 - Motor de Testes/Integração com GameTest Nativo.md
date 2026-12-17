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

## Spike da F2 (critério de saída)
- [ ] Um cenário YAML executado via `/test` e via servidor de GameTest em 26.1.
- [ ] Falha de asserção reportada com esperado × obtido.
- [ ] Teste parametrizado gerando N instâncias.
