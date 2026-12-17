package dev.craftai.example.block;

import com.mojang.serialization.MapCodec;
import dev.craftai.example.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

public class CrusherBlock extends BaseEntityBlock {
    public static final MapCodec<CrusherBlock> CODEC = simpleCodec(CrusherBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public CrusherBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrusherBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModContent.CRUSHER_BE.get(),
                (lvl, pos, st, be) -> be.serverTick(lvl, pos, st));
    }

    /** Clique com minério: insere na entrada. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!CrusherRecipes.isInput(stack.getItem())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CrusherBlockEntity be) {
            try (Transaction tx = Transaction.openRoot()) {
                int inserted = be.items().insert(CrusherBlockEntity.INPUT, ItemResource.of(stack), stack.getCount(), tx);
                tx.commit();
                if (!player.getAbilities().instabuild) {
                    stack.shrink(inserted);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Mão vazia: agachado retira a saída; normal mostra o estado. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CrusherBlockEntity be) {
            if (player.isShiftKeyDown()) {
                ItemResource out = be.items().getResource(CrusherBlockEntity.OUTPUT);
                int amount = be.items().getAmountAsInt(CrusherBlockEntity.OUTPUT);
                if (!out.isEmpty()) {
                    be.items().set(CrusherBlockEntity.OUTPUT, ItemResource.EMPTY, 0);
                    player.getInventory().placeItemBackInInventory(out.toStack(amount));
                }
            } else {
                player.sendOverlayMessage(Component.translatable("message.craftai_example.crusher.status",
                        be.energy().getAmountAsInt(), CrusherBlockEntity.ENERGY_CAPACITY,
                        be.progress(), CrusherBlockEntity.processTicks()));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
