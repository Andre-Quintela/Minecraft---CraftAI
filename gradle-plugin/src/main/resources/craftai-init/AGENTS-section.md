<!-- craftai:begin -->
## Validar features no jogo com o CraftAI
O servidor MCP `craftai` (ver `.mcp.json`) controla uma instância real do Minecraft com este mod. Fluxo obrigatório:
1. **Spec primeiro.** Leia `docs/features/<feature>.md` (regras R1, R2…; modelo em `docs/features/_TEMPLATE.md`).
   Sem spec, proponha uma antes de testar.
2. **Instância:** `instance_start` (`server` para lógica; `client` + `world_open` para visual/GUI). Corrija
   `BUILD_FAILED` pelo arquivo:linha. Depois de mudar código Java, use `instance_restart`.
3. **Determinismo:** `time_control freeze` → montar a arena com `batch_execute` → `wait_ticks N` ou `wait_until` →
   medir (`check_conditions`, `inspect`, `world_get_blocks`, `world_get_entities`). Esperas sempre em ticks.
4. **Relato por regra:** ✅/❌/não verificada, valores observado × esperado, evidência. Separe fato, hipótese e sugestão.
5. **Regressão:** registre o que validou como cenário YAML em `src/craftai/scenarios/_drafts/` (`scenario_validate` →
   `scenario_run`). Aprovar (`./gradlew craftaiApprove`) é ação humana: nunca rode nem edite `src/craftai/manifest.json`.
6. **Limites:** não altere spec nem testes aprovados para fazê-los passar. Pare após 3 tentativas falhas na mesma regra
   e entregue um diagnóstico. Em `GAME_CRASHED`, leia o crash report indicado.
7. Encerre com `instance_stop`.

Detalhes: skill `.claude/skills/craftai-validate-feature/SKILL.md`.
<!-- craftai:end -->
