# Inspetores semânticos: expondo o estado do seu mod ao CraftAI

Sem nada a fazer, o CraftAI já enxerga capabilities (itens, energia, fluidos) e o NBT dos block entities. Um **inspetor**
dá ao agente campos com nome e significado (`status`, `progress`, `recipe`...) e ganchos de teste (ações), estáveis
entre versões. Decisão: ADR-026 (no Vault).

O registro é por IMC: **o mod não depende do CraftAI** (nem em compilação). Sem a ponte instalada, a mensagem é
descartada e nada muda no jar publicado.

```java
// No construtor do mod:
modBus.addListener(InterModEnqueueEvent.class, e -> InterModComms.sendTo("craftai_bridge", "inspector", () -> Map.of(
        "blockEntity", ModBlockEntities.CRUSHER.get(),               // BlockEntityType<?> ou "modid:id"
        "fields", (Function<BlockEntity, Map<String, ?>>) be -> {
            var c = (CrusherBlockEntity) be;
            return Map.of("status", c.status(), "progress", c.progress());
        },
        "actions", Map.of(                                            // opcional
                "set_progress", (BiFunction<BlockEntity, Map<String, Object>, Object>) (be, args) -> {
                    ((CrusherBlockEntity) be).debugSetProgress(((Number) args.get("value")).intValue());
                    return null;
                }),
        "actionDocs", Map.of("set_progress", "Pula o progresso para {value}"))));  // opcional
```

- Valores aceitos (campos e retorno das ações): números, booleanos, textos, enums (viram nome em minúsculas),
  `ItemStack` (`{item, count}`), `Map` (campos aninhados, acessados por `a.b`), `List`/arrays e `null`.
- Argumentos das ações chegam como `Integer`/`Long`, `Double`, `Boolean`, `String`, `List` e `Map`.
- Exceção lançada numa ação vira erro para o agente com a mensagem (útil para validar argumentos).
- Campos e ações rodam na thread do servidor.

Exemplo completo: `example-mod/src/main/java/dev/craftai/example/CraftAIInspectors.java`.

## O que o agente ganha
- `inspect` traz `inspector: {mod, fields, actions}`.
- `check_conditions` e cenários aceitam `{inspector: {pos, field: progress, min: 9, max: 11}}` ou
  `{inspector: {pos, field: status, equals: processing}}`.
- `inspector_action {pos, action, args}` (ferramenta) e o passo de cenário `inspector_action: {pos, action, args}`.
  Cenário de exemplo: `example-mod/src/craftai/scenarios/crusher/inspector.yaml`.
