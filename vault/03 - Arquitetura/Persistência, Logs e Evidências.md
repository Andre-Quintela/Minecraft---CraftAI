---
tipo: arquitetura
status: aceito
tags: [craftai, tipo/arquitetura]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[Relatórios]]", "[[Auditoria e Reprodutibilidade]]", "[[Isolamento de Mundos]]"]
---

# Persistência, Logs e Evidências

## No repositório do mod (versionado)
```
src/gametest/                       # source set de teste (nome a confirmar com o plugin)
└── resources/
    ├── craftai/
    │   ├── scenarios/              # cenários aprovados e rascunhos
    │   │   ├── crusher/basic_processing.yaml
    │   │   └── _drafts/
    │   ├── manifest.json           # hashes dos cenários aprovados (ADR-015)
    │   └── golden/                 # golden images (F4)
    └── data/<modid>/structure/     # structure templates (.nbt) das arenas
docs/features/                      # specs de feature (ADR-016)
```

## No diretório de execução (não versionado)
```
run/craftai/
├── worlds/
│   ├── persistent/                 # mundo da instância persistente
│   └── ephemeral/<run-id>/         # cópia por execução, apagada ao final (configurável)
├── runs/<run-id>/
│   ├── summary.md / summary.json   # resumo para o agente
│   ├── junit.xml
│   ├── report.html                 # F3
│   ├── run.json                    # versões, seed, configuração, hashes (RNF-12)
│   └── evidence/<step>/            # screenshots, snapshots, trechos de log
├── sessions/<session-id>/
│   ├── trace.jsonl                 # ações da exploração (base do rascunho)
│   └── evidence/
└── audit/audit-YYYY-MM-DD.jsonl    # auditoria (RNF-06)
```

## Modelo de resultado único
Um único modelo interno (`RunResult` → `ScenarioResult` → `StepResult` → `AssertionResult` + `EvidenceRef[]`) alimenta os três formatos de [[ADR-018 Formatos de Relatório]].

## Retenção
- Evidências de execuções que passaram: mantidas por N execuções (padrão 20).
- Execuções que falharam: mantidas até limpeza explícita.
- Auditoria: rotação diária.
