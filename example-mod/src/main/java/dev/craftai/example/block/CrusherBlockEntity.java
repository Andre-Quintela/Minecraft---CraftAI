package dev.craftai.example.block;

import dev.craftai.example.BugFlags;
import dev.craftai.example.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Triturador: 1 minério → 2 pós em {@link #PROCESS_TICKS} ticks, consumindo {@link #ENERGY_PER_TICK} FE/tick.
 * Slot 0 = entrada (só aceita minérios com receita), slot 1 = saída (só extração).
 * Comportamento esperado: docs/features/crusher.md.
 */
public class CrusherBlockEntity extends BlockEntity implements net.minecraft.world.MenuProvider {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int PROCESS_TICKS = 200;
    public static final int ENERGY_PER_TICK = 20;
    public static final int ENERGY_CAPACITY = 10_000;
    public static final int MAX_ENERGY_INPUT = 1_000;

    private final ItemStacksResourceHandler items = new ItemStacksResourceHandler(2) {
        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index == INPUT && CrusherRecipes.isInput(resource.getItem());
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return index == OUTPUT ? super.extract(index, resource, amount, transaction) : 0;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            setChanged();
        }
    };

    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(ENERGY_CAPACITY, MAX_ENERGY_INPUT, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    private int progress;

    /** Dados sincronizados com o menu (R11): progresso, ciclo, energia, capacidade. */
    private final net.minecraft.world.inventory.ContainerData menuData = new net.minecraft.world.inventory.ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> processTicks();
                case 2 -> energy.getAmountAsInt();
                case 3 -> ENERGY_CAPACITY;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // somente leitura no servidor
        }

        @Override
        public int getCount() {
            return 4;
        }
    };

    public net.minecraft.world.inventory.ContainerData menuData() {
        return menuData;
    }

    @Override
    public net.minecraft.network.chat.Component getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("block.craftai_example.crusher");
    }

    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
                                                                           net.minecraft.world.entity.player.Player player) {
        return new dev.craftai.example.menu.CrusherMenu(id, inventory, this);
    }

    public CrusherBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.CRUSHER_BE.get(), pos, state);
    }

    public static int processTicks() {
        return BugFlags.FAST_PROCESSING.on() ? PROCESS_TICKS / 2 : PROCESS_TICKS;
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        ItemResource input = items.getResource(INPUT);
        Item result = input.isEmpty() ? null : CrusherRecipes.resultFor(input.getItem());
        if (result == null || !canAcceptOutput(result)) {
            setProgress(0);
            setLit(level, pos, state, false);
            return;
        }
        if (!BugFlags.FREE_ENERGY.on()) {
            int stored = energy.getAmountAsInt();
            if (stored < ENERGY_PER_TICK) {
                setLit(level, pos, state, false);
                return; // sem energia: pausa sem perder o progresso
            }
            energy.set(stored - ENERGY_PER_TICK);
        }
        setLit(level, pos, state, true);
        if (progress + 1 < processTicks()) {
            setProgress(progress + 1);
            return;
        }
        // Ciclo completo: consome 1 entrada e gera a saída.
        int inAmount = items.getAmountAsInt(INPUT);
        items.set(INPUT, inAmount > 1 ? input : ItemResource.EMPTY, inAmount - 1);
        int produced = BugFlags.SINGLE_OUTPUT.on() ? 1 : CrusherRecipes.OUTPUT_COUNT;
        int current = items.getAmountAsInt(OUTPUT);
        int max = new ItemStack(result).getMaxStackSize();
        items.set(OUTPUT, ItemResource.of(result), Math.min(max, current + produced));
        setProgress(0);
    }

    private boolean canAcceptOutput(Item result) {
        ItemResource out = items.getResource(OUTPUT);
        if (out.isEmpty()) {
            return true;
        }
        if (!out.is(result)) {
            return false;
        }
        if (BugFlags.VOID_OVERFLOW.on()) {
            return true;
        }
        return items.getAmountAsInt(OUTPUT) + CrusherRecipes.OUTPUT_COUNT <= out.getMaxStackSize();
    }

    private void setProgress(int value) {
        if (progress != value) {
            progress = value;
            setChanged();
        }
    }

    private static void setLit(Level level, BlockPos pos, BlockState state, boolean lit) {
        if (state.getValue(CrusherBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(CrusherBlock.LIT, lit), 3);
        }
    }

    public ItemStacksResourceHandler items() {
        return items;
    }

    /** Handler exposto via capability (mesmo objeto; as regras de slot estão no próprio handler). */
    public ItemStacksResourceHandler automationItems() {
        return items;
    }

    public SimpleEnergyHandler energy() {
        return energy;
    }

    public int progress() {
        return progress;
    }

    /** Estado lógico atual (mesmas regras do serverTick): idle, blocked, no_energy ou processing. */
    public String status() {
        ItemResource input = items.getResource(INPUT);
        Item result = input.isEmpty() ? null : CrusherRecipes.resultFor(input.getItem());
        if (result == null) return "idle";
        if (!canAcceptOutput(result)) return "blocked";
        if (!BugFlags.FREE_ENERGY.on() && energy.getAmountAsInt() < ENERGY_PER_TICK) return "no_energy";
        return "processing";
    }

    /** Pó que a entrada atual produz, ou null. */
    public Item currentResult() {
        ItemResource input = items.getResource(INPUT);
        return input.isEmpty() ? null : CrusherRecipes.resultFor(input.getItem());
    }

    /** Só para testes (ação de inspetor): pula o progresso para um valor dentro do ciclo. */
    public void debugSetProgress(int value) {
        if (value < 0 || value >= processTicks()) {
            throw new IllegalArgumentException("progresso deve estar em [0, " + (processTicks() - 1) + "]");
        }
        setProgress(value);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        items.serialize(output.child("items"));
        energy.serialize(output.child("energy"));
        if (!BugFlags.PROGRESS_NOT_SAVED.on()) {
            output.putInt("progress", progress);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("items").ifPresent(items::deserialize);
        input.child("energy").ifPresent(energy::deserialize);
        progress = Math.max(0, input.getIntOr("progress", 0));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            for (int i = 0; i < items.size(); i++) {
                ItemResource res = items.getResource(i);
                if (!res.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                            res.toStack(items.getAmountAsInt(i)));
                }
            }
        }
    }
}
