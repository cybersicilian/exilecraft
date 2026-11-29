package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The old stockpile stake, kept registered (uncraftable, out of the creative tabs) so worlds that have stakes load.
 * Stockpiles are roped stick posts now ({@link StickPostBlock}); a stake turns into a post as soon as it loads.
 * What follows describes how stakes used to work. A stockpile stake: wooden stakes and twine driven into the ground. Place one at each of two opposite corners of a
 * floor area, outside it, and the ground between them becomes a stockpile (design bible: Storage). A new stake pairs
 * with the nearest lone stake it could. Breaking either stake unmarks it;
 * the blocks stay. The owning stake carries a slate tally; right-click a stake with an empty hand to open the view.
 */
public final class StockpileStakeBlock extends BaseEntityBlock {
    public static final MapCodec<StockpileStakeBlock> CODEC = simpleCodec(StockpileStakeBlock::new);
    private static final VoxelShape SHAPE = box(6, 0, 6, 10, 13, 10);

    public StockpileStakeBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StockpileStakeBlockEntity(pos, state); }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = defaultBlockState();
        return s.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? s : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && !state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    /** An old stake set down from a leftover item turns into a stick post like any other. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel sl) StockpileWatcher.convertOldStake(sl, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) StockpileData.get(sl).removeByStake(pos);
        super.onRemove(state, level, pos, newState, moved);
    }
}
