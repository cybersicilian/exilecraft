package com.cybersicilian.exile_core.wiring;

import net.minecraft.world.phys.shapes.Shapes;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The breaker (#1117, Satisfactory's fuses): an FE line comes in on top, the load goes out underneath, and the handle
 * faces whoever placed it: up closed, dropped when tripped. A load that steadily draws more than the line gives trips it ({@link BreakerBlockEntity});
 * then nothing passes until someone walks up and throws the handle back (or, set down by a holder of Engineering's Fuse
 * Box, it throws itself back once the fault clears). Throwing a closed one opens it by hand. Works
 * on any FE carrier (Exile wires, Oritech cables); a line without one behaves as before.
 */
public final class BreakerBlock extends FacingEntityBlock {
    public static final MapCodec<BreakerBlock> CODEC = simpleCodec(BreakerBlock::new);
    public static final BooleanProperty TRIPPED = BooleanProperty.create("tripped");
    /** Current comes in here and goes out the opposite face. */
    public static final Direction LINE = Direction.UP, LOAD = Direction.DOWN;

    public BreakerBlock(Properties props) {
        super(Shapes.or(box(1, 1, 5, 15, 15, 16), box(3, 3, 4, 14, 12, 5), box(5, 0, 7, 11, 16, 13)), props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TRIPPED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(TRIPPED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof BreakerBlockEntity be) {
            boolean reset = state.getValue(TRIPPED);
            be.throwHandle(sl);
            if (reset) com.cybersicilian.exile_core.event.HandActs.breakerReset(player);   // Engineering (#2145)
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BreakerBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Wiring.BREAKER_BE.get(), BreakerBlockEntity::serverTick);
    }
}
