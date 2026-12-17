---
tipo: mcp
status: proposto
tags: [craftai, tipo/mcp, componente/skills]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-017 Distribuição via Plugin Gradle e Skills]]", "[[EP-09 Skills Básicas para Agentes]]", "[[Ciclo Agêntico e Responsabilidades]]"]
---

# Pacote de Skills para Agentes

O valor do CraftAI depende de o agente seguir um fluxo disciplinado. O pacote ensina esse fluxo.

## Conteúdo
| Peça | Público | Fase |
|---|---|---|
| Skill "validar feature no jogo" (UC-01) | Claude Code | F1 |
| Skill "gerar teste de regressão" (UC-02) | Claude Code | F2 |
| Skill "diagnosticar falha" (UC-04) | Claude Code | F2 |
| Skill "escrever spec de feature" | Claude Code | F2 |
| `AGENTS.md` com as mesmas regras em formato genérico | Qualquer agente | F1 |

## Regras que as skills impõem ao agente
1. Ler ou criar a spec antes de testar ([[Specs de Feature]]).
2. Preferir `batch_execute` e cenários a muitas chamadas primitivas.
3. Esperas sempre em ticks, com limite.
4. **Nunca alterar um cenário aprovado para fazê-lo passar**; se a spec mudou, atualizar a spec e pedir aprovação humana ([[Proteção de Testes Aprovados]]).
5. Após 3 falhas na mesma asserção, parar e entregar diagnóstico ([[Limites de Iteração e Escalonamento]]).
6. Diferenciar no relato: fato observado × hipótese × sugestão.
7. Rodar a suíte de regressão antes de declarar a tarefa concluída.
