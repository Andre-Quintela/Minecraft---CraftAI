package dev.craftai.example;

import dev.craftai.example.block.CreativeGeneratorBlock;
import dev.craftai.example.block.CreativeGeneratorBlockEntity;
import dev.craftai.example.block.CrusherBlock;
import dev.craftai.example.block.CrusherBlockEntity;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CraftAIExample.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CraftAIExample.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CraftAIExample.MODID);
    private static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, CraftAIExample.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CraftAIExample.MODID);

    public static final DeferredBlock<CrusherBlock> CRUSHER = BLOCKS.registerBlock("crusher", CrusherBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.5f).sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final DeferredBlock<CreativeGeneratorBlock> CREATIVE_GENERATOR = BLOCKS.registerBlock(
            "creative_generator", CreativeGeneratorBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0f, 3600000.0f).noLootTable());

    public static final DeferredItem<?> CRUSHER_ITEM = ITEMS.registerSimpleBlockItem(CRUSHER);
    public static final DeferredItem<?> CREATIVE_GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(CREATIVE_GENERATOR);
    public static final DeferredItem<Item> IRON_DUST = ITEMS.registerSimpleItem("iron_dust");
    public static final DeferredItem<Item> GOLD_DUST = ITEMS.registerSimpleItem("gold_dust");
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.registerSimpleItem("copper_dust");

    public static final Supplier<BlockEntityType<CrusherBlockEntity>> CRUSHER_BE = BLOCK_ENTITIES.register("crusher",
            () -> new BlockEntityType<>(CrusherBlockEntity::new, Set.of(CRUSHER.get())));
    public static final Supplier<BlockEntityType<CreativeGeneratorBlockEntity>> CREATIVE_GENERATOR_BE =
            BLOCK_ENTITIES.register("creative_generator",
                    () -> new BlockEntityType<>(CreativeGeneratorBlockEntity::new, Set.of(CREATIVE_GENERATOR.get())));

    public static final Supplier<net.minecraft.world.inventory.MenuType<dev.craftai.example.menu.CrusherMenu>> CRUSHER_MENU =
            MENUS.register("crusher", () -> new net.minecraft.world.inventory.MenuType<>(dev.craftai.example.menu.CrusherMenu::new,
                    net.minecraft.world.flag.FeatureFlags.VANILLA_SET));

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.craftai_example"))
            .icon(() -> CRUSHER_ITEM.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(CRUSHER_ITEM.get());
                out.accept(CREATIVE_GENERATOR_ITEM.get());
                out.accept(IRON_DUST.get());
                out.accept(GOLD_DUST.get());
                out.accept(COPPER_DUST.get());
            })
            .build());

    private ModContent() {}

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
    }
}
