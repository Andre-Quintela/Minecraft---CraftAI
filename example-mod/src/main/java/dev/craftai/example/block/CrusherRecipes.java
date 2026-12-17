package dev.craftai.example.block;

import dev.craftai.example.ModContent;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Receitas fixas do Triturador: 1 minério/minério bruto → 2 pós. Ver docs/features/crusher.md. */
public final class CrusherRecipes {
    public static final int OUTPUT_COUNT = 2;
    private static final Map<Item, Supplier<Item>> RECIPES = Map.of(
            Items.RAW_IRON, ModContent.IRON_DUST,
            Items.IRON_ORE, ModContent.IRON_DUST,
            Items.DEEPSLATE_IRON_ORE, ModContent.IRON_DUST,
            Items.RAW_GOLD, ModContent.GOLD_DUST,
            Items.GOLD_ORE, ModContent.GOLD_DUST,
            Items.DEEPSLATE_GOLD_ORE, ModContent.GOLD_DUST,
            Items.RAW_COPPER, ModContent.COPPER_DUST,
            Items.COPPER_ORE, ModContent.COPPER_DUST,
            Items.DEEPSLATE_COPPER_ORE, ModContent.COPPER_DUST);

    private CrusherRecipes() {}

    public static @Nullable Item resultFor(Item input) {
        Supplier<Item> out = RECIPES.get(input);
        return out == null ? null : out.get();
    }

    public static boolean isInput(Item input) {
        return RECIPES.containsKey(input);
    }
}
