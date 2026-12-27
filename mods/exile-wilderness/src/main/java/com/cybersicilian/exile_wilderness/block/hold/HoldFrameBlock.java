package com.cybersicilian.exile_wilderness.block.hold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Each frame is a player-defined limit: it is consumed as the neighbouring shell grows into it. */
public final class HoldFrameBlock extends HoldShellBlock {
    public HoldFrameBlock(Properties properties) { super(properties); }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return true; }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean neighbour = false;
        for (Direction direction : Direction.values()) {
            BlockPos adjacent = pos.relative(direction);
            if (!level.hasChunkAt(adjacent)) continue;
            BlockState next = level.getBlockState(adjacent);
            if (next.is(HoldBlocks.SHELL.get()) && next.getValue(WATERLOGGED)) {
                neighbour = true;
                break;
            }
        }
        if (HoldGrowth.canGrow(state.is(this), state.getValue(WATERLOGGED), neighbour)) {
            level.setBlock(pos, HoldBlocks.SHELL.get().defaultBlockState().setValue(WATERLOGGED, true), Block.UPDATE_ALL);
        }
    }
}
