package dev.craftai.example;

import dev.craftai.example.block.CreativeGeneratorBlockEntity;
import dev.craftai.example.block.CrusherBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Mod de exemplo / piloto do CraftAI (ADR-021).
 * Contém a máquina de referência (Triturador) usada para validar o framework.
 * Spec: docs/features/crusher.md
 */
@Mod(CraftAIExample.MODID)
public final class CraftAIExample {
    public static final String MODID = "craftai_example";
    public static final Logger LOG = LoggerFactory.getLogger("CraftAI Example");

    public CraftAIExample(IEventBus modBus) {
        ModContent.register(modBus);
        modBus.addListener(CraftAIExample::registerCapabilities);
        // Inspetor semântico para o CraftAI, por IMC (sem dependência de compilação; ignorado sem a ponte).
        modBus.addListener(net.neoforged.fml.event.lifecycle.InterModEnqueueEvent.class, CraftAIInspectors::enqueue);
        if (!BugFlags.active().isEmpty()) {
            LOG.warn("Bugs plantados ativos: {}", BugFlags.active());
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModContent.CRUSHER_BE.get(),
                (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModContent.CRUSHER_BE.get(),
                (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModContent.CREATIVE_GENERATOR_BE.get(),
                (be, side) -> CreativeGeneratorBlockEntity.SOURCE);
    }
}
