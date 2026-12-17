package dev.craftai.example;

import dev.craftai.example.block.CrusherBlockEntity;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;

/**
 * Inspetor semântico do triturador para o CraftAI (EP-19). Usa só IMC com tipos do JDK/Minecraft: o mod não depende do
 * CraftAI e, sem a ponte instalada, a mensagem é descartada. Modelo para outros mods: veja docs/inspetores.md.
 */
final class CraftAIInspectors {
    private CraftAIInspectors() {}

    static void enqueue(InterModEnqueueEvent event) {
        InterModComms.sendTo("craftai_bridge", "inspector", () -> Map.of(
                "blockEntity", ModContent.CRUSHER_BE.get(),
                "fields", (Function<BlockEntity, Map<String, ?>>) be -> {
                    CrusherBlockEntity c = (CrusherBlockEntity) be;
                    Map<String, Object> f = new LinkedHashMap<>();
                    f.put("status", c.status());
                    f.put("progress", c.progress());
                    f.put("processTicks", CrusherBlockEntity.processTicks());
                    f.put("energy", c.energy().getAmountAsInt());
                    f.put("energyPerTick", CrusherBlockEntity.ENERGY_PER_TICK);
                    var result = c.currentResult();
                    f.put("result", result == null ? null : String.valueOf(BuiltInRegistries.ITEM.getKey(result)));
                    return f;
                },
                "actions", Map.of(
                        "set_progress", (BiFunction<BlockEntity, Map<String, Object>, Object>) (be, args) -> {
                            Object v = args.get("value");
                            if (!(v instanceof Number n)) throw new IllegalArgumentException("informe value (inteiro)");
                            ((CrusherBlockEntity) be).debugSetProgress(n.intValue());
                            return ((CrusherBlockEntity) be).progress();
                        }),
                "actionDocs", Map.of("set_progress", "Pula o progresso do ciclo atual para {value} (0..processTicks-1)")));
    }
}
