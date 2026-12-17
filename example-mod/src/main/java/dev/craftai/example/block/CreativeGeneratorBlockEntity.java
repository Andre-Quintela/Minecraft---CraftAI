package dev.craftai.example.block;

import dev.craftai.example.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Gerador criativo: energia infinita, empurra até {@link #PUSH_PER_TICK} FE/tick para cada vizinho. */
public class CreativeGeneratorBlockEntity extends BlockEntity {
    public static final int PUSH_PER_TICK = 1_000;

    /** Fonte infinita (só extração) exposta como capability. */
    public static final EnergyHandler SOURCE = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return Integer.MAX_VALUE;
        }

        @Override
        public long getCapacityAsLong() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return amount;
        }
    };

    public CreativeGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.CREATIVE_GENERATOR_BE.get(), pos, state);
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        for (Direction dir : Direction.values()) {
            EnergyHandler target = level.getCapability(Capabilities.Energy.BLOCK, pos.relative(dir), dir.getOpposite());
            if (target != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    target.insert(PUSH_PER_TICK, tx);
                    tx.commit();
                }
            }
        }
    }
}
