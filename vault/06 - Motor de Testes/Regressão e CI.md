---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-17
relacionados: ["[[EP-14 Regressão em CI e JUnit]]", "[[CI e Execução Headless]]", "[[Proteção de Testes Aprovados]]"]
---

# Regressão e CI

## Execução local
`./gradlew craftaiTest` → servidor de GameTest headless (`runCraftaiGameTest`, diretório `run/craftai/gametest/`) → todos os
cenários **aprovados** → resumo no console + JUnit XML em `build/craftai/gametest/junit.xml`. Código de saída ≠ 0 se algum falhar.

**Implementado (2026-12-16):** `craftaiTest`, `craftaiCompileRegression` (aplica o manifesto e falha em "teste modificado"),
`-Pcraftai.includeUnapproved=true` (inclui os não aprovados; os aprovados continuam conferidos),
`-Pcraftai.tests=<seletor>` (ex.: `meumod:crusher/*`, repassado como `--tests` ao servidor de GameTest) e
`-Pcraftai.repeat=N` (`--repeatCount`; cada repetição aparece no JUnit). Medição de referência: suíte do triturador
×20 = 180 execuções, 0 falhas.
Feitos em 2026-12-17: taxa de instabilidade agregada, `run.json` + `-Pcraftai.replay=<run-id>`, pacote de evidências
por falha no relatório, contador de falhas consecutivas e `-Pcraftai.tags=gui,!lento` (filtra pelo campo `tags` dos
cenários: com nomes positivos, só os que têm ao menos um; `!tag` exclui).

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
        with: { name: craftai-report, path: build/craftai/gametest/ }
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

**Job de estabilidade (implementado em 2026-12-17):** `.github/workflows/stability.yml` (semanal + manual) roda
`craftaiTest -Pcraftai.repeat=100`. O `craftaiReport` agrega as execuções por cenário: `report.html` ganha a tabela
"Estabilidade" (execuções, falhas, taxa, diagnóstico estável / falha sempre / INSTÁVEL) e o log avisa cada cenário instável.
