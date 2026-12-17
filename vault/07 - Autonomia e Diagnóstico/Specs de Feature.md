---
tipo: autonomia
status: aceito
tags: [craftai, tipo/autonomia]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-016 Specs de Feature como Fonte da Verdade]]", "[[Template Spec de Feature]]", "[[Modelo de Cenário]]"]
---

# Specs de Feature

Decisão em [[ADR-016 Specs de Feature como Fonte da Verdade]]. Formato em [[Template Spec de Feature]].

## Onde ficam
No repositório do mod: `docs/features/<feature>.md` (Markdown com frontmatter).

## Exemplo resumido
```markdown
# Feature: Triturador
## Comportamento esperado
- R1: 1 minério de ferro → 2 pós de ferro em 200 ticks (±0) com energia suficiente.
- R2: Consome 20 FE/tick durante o processamento.
- R3: Sem energia, não progride e não perde o item.
## Comportamentos intencionais
- A saída não é ejetada automaticamente (o jogador precisa de um funil).
```

## Cobertura
O CraftAI cruza `covers:` dos cenários com as regras da spec e reporta regras **sem cobertura** (RF-32). Regras sem cenário são o próximo alvo do agente.

## Ciclo de vida
Spec escrita (pelo agente ou pelo humano) → revisada pelo humano → cenários gerados → aprovados. Mudança de intenção = mudar primeiro a spec.
