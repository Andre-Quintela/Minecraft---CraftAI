---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[EP-14 Regressão em CI e JUnit]]", "[[CI e Execução Headless]]", "[[Proteção de Testes Aprovados]]"]
---

# Regressão e CI

## Execução local
`./gradlew craftaiTest` → servidor dedicado headless efêmero → todos os cenários **aprovados** → resumo + JUnit XML.
Opções: `--scenario <id>`, `--tag <tag>`, `--include-drafts`, `--repeat N` (para medir flaky).

## Execução em CI (exemplo conceitual, GitHub Actions)
```yaml
jobs:
  craftai:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: 25 }
      - run: ./gradlew craftaiTest
      - uses: actions/upload-artifact@v4
        if: always()
        with: { name: craftai-report, path: run/craftai/runs/ }
```
- Cenários só de servidor rodam sem display.
- Cenários com passos de cliente (F3+) usam cliente headless: HeadlessMC com Xvfb ([[CI e Execução Headless]]).

## Política de resultado
| Situação | Resultado do job |
|---|---|
| Todos os aprovados passaram | ✅ |
| Algum aprovado falhou | ❌ |
| Cenário aprovado modificado sem atualização do manifesto | ❌ com mensagem "teste modificado" ([[Proteção de Testes Aprovados]]) |
| Rascunhos falhando | ⚠️ não bloqueia (informativo) |
| Cenário flaky detectado (`--repeat`) | ❌ no job de estabilidade |
