package dev.craftai.example.menu;

import dev.craftai.example.BugFlags;
import dev.craftai.example.ModContent;
import dev.craftai.example.block.CrusherBlockEntity;
import dev.craftai.example.block.CrusherRecipes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/**
 * Menu do triturador (spec R11): slot 0 = entrada (só minérios com receita), slot 1 = saída (só retirar), 2..37 =
 * inventário do jogador. Dados sincronizados: 0 = progresso, 1 = ciclo, 2 = energia, 3 = capacidade.
 */
public class CrusherMenu extends AbstractContainerMenu {
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_MAX_PROGRESS = 1;
    public static final int DATA_ENERGY = 2;
    public static final int DATA_CAPACITY = 3;
    private static final int MACHINE_SLOTS = 2;

    private final ContainerData data;
    private final ContainerLevelAccess access;

    /** Cliente. */
    public CrusherMenu(int id, Inventory inventory) {
        this(id, inventory, new ItemStacksResourceHandler(2), new SimpleContainerData(4), ContainerLevelAccess.NULL);
    }

    /** Servidor. */
    public CrusherMenu(int id, Inventory inventory, CrusherBlockEntity be) {
        this(id, inventory, be.items(), be.menuData(), ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()));
    }

    private CrusherMenu(int id, Inventory inventory, ItemStacksResourceHandler items, ContainerData data, ContainerLevelAccess access) {
        super(ModContent.CRUSHER_MENU.get(), id);
        this.data = data;
        this.access = access;
        addSlot(new ResourceHandlerSlot(items, items::set, CrusherBlockEntity.INPUT, 56, 35) {
            @Override
            public boolean mayPickup(Player player) {
                return !getItem().isEmpty(); // o jogador pode retirar a entrada pela GUI (a automação, não)
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return BugFlags.GUI_ACCEPTS_ANY.on() || CrusherRecipes.isInput(stack.getItem());
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                // A capacidade do handler é 0 para itens sem receita; o bug plantado ignora esse filtro na GUI.
                return BugFlags.GUI_ACCEPTS_ANY.on() ? stack.getMaxStackSize() : super.getMaxStackSize(stack);
            }
        });
        addSlot(new ResourceHandlerSlot(items, items::set, CrusherBlockEntity.OUTPUT, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return !getItem().isEmpty();
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        addDataSlots(data);
    }

    public int data(int index) {
        return data.get(index);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < MACHINE_SLOTS) {
            if (!moveItemStackTo(stack, MACHINE_SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else if (CrusherRecipes.isInput(stack.getItem()) || BugFlags.GUI_ACCEPTS_ANY.on()) {
            if (!moveItemStackTo(stack, CrusherBlockEntity.INPUT, CrusherBlockEntity.INPUT + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModContent.CRUSHER.get());
    }
}
