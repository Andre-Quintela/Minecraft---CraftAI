---
tipo: testes
status: proposto
tags: [craftai, tipo/testes]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-018 Formatos de Relatório]]", "[[Persistência, Logs e Evidências]]"]
---

# Relatórios

Decisão em [[ADR-018 Formatos de Relatório]].

## Resumo para o agente (F1)
```markdown
# Execução r-0142 — FALHOU (1/3 cenários)
- ✅ crusher/basic_processing (212 ticks)
- ❌ crusher/no_energy — passo 4: assert_never `inventory.contains iron_dust` durante 300 ticks
  - esperado: nenhum pó | obtido: 1 iron_dust no tick 205
  - evidências: run/craftai/runs/r-0142/evidence/no_energy/step-4/
  - logs: 0 ERROR, 1 WARN ("Crusher has no energy capability on side WEST")
- ✅ generator/output
Testes modificados: nenhum · Falhas consecutivas nesta asserção: 2/3
```
Regras: sem dumps; números e referências; avisos de fragilidade (NBT cru) e de contagem de iterações.

## JUnit XML (F2)
Um `testsuite` por execução, um `testcase` por cenário (ou por linha parametrizada), com a mensagem de falha = esperado × obtido.

## Estado (2026-12-16)
- Resumo para o agente: resposta compacta de `scenario_run` (por instância: status, ticks, mensagem, passo que falhou com
  esperado × obtido) + `reportDir` e, na falha, o ponteiro para as evidências.
- JUnit XML: `scenario_run` (`JUnitXml`) e a regressão (`--report` nativo do servidor de GameTest).
- HTML: `HtmlReport` — ver [[EP-16 Relatório HTML]]. Evidências por falha coletadas pela ponte (`ScenarioExecution`).

## Relatório HTML (F3)
Página estática por execução: lista de cenários, timeline de passos por tick, esperado × obtido, screenshots lado a lado, trechos de log, link para o cenário e a spec.
