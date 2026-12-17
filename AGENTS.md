# AGENTS.md — CraftAI

Instruções para agentes de IA (qualquer ferramenta) que trabalham **neste repositório** ou que **usam o CraftAI** para
testar um mod.

## Usando o CraftAI para validar um mod
O servidor MCP `craftai` (ver `.mcp.json`) controla uma instância real do Minecraft com o mod. Fluxo obrigatório:
1. **Spec primeiro.** Leia `docs/features/<feature>.md` (regras R1, R2…). Sem spec, proponha uma antes de testar.
2. **Instância:** `instance_start` (`server` para lógica; `client` + `world_open` para visual). Corrija `BUILD_FAILED`
   pelo arquivo:linha. Depois de mudar código Java, use `instance_restart`.
3. **Determinismo:** `time_control freeze` → montar a arena com `batch_execute` → `wait_ticks N` ou `wait_until` → medir
   (`check_conditions`, `inspect`, `world_get_blocks`, `world_get_entities`). Esperas sempre em ticks.
4. **Relato por regra:** ✅/❌/não verificada, valores observado × esperado, evidência. Separe fato, hipótese e sugestão.
5. **Regressão:** registre o que validou como cenário YAML em `src/craftai/scenarios/_drafts/` (`scenario_validate` →
   `scenario_run`). Aprovar (`./gradlew craftaiApprove`) é ação humana: nunca rode nem edite `src/craftai/manifest.json`.
6. **Limites:** não altere spec nem testes aprovados para fazê-los passar. Pare após 3 tentativas falhas na mesma regra
   e entregue um diagnóstico. Em `GAME_CRASHED`, leia o crash report indicado.
7. Encerre com `instance_stop`.

A skill detalhada para Claude Code está em `skills/claude-code/craftai-validate-feature/SKILL.md`.

## Contribuindo com o código do CraftAI
- As decisões vivem nas ADRs em `vault/11 - Decisões Arquiteturais (ADRs)/` (fonte da verdade). Leia `CONTRIBUTING.md`.
- Build: `./gradlew build`. Jar do MCP: `./gradlew :mcp-server:fatJar`. Instalar para mods externos: `./gradlew craftaiInstallLocal` (depois `./gradlew craftaiInit` no mod). Regressão do mod de exemplo:
  `./gradlew :example-mod:craftaiTest -Pcraftai.includeUnapproved=true`.
- O CraftAI **não altera código-fonte** do mod testado e não tem ferramenta para aprovar testes (ADR-014/015).
- Ferramentas MCP: tipadas, respostas compactas, erros com `nextStep`. Nada de execução de código arbitrário (ADR-010).
