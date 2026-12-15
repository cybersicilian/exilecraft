package com.cybersicilian.exile_frontier.eldritch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The hanging root (#2380): roots with no plant above them. A root with open air under it lengthens by one block on
 * a random tick, down to {@value #LONGEST} blocks below the solid block the strand hangs from, so a strand cut for
 * building grows back. It never grows from a strand that hangs from nothing.
 */
public final class HangingRootBlock extends Block {
    /** The longest strand, in blocks, and the one-in chance a random tick lengthens it. */
    static final int LONGEST = 6, GROW_IN = 6;

    public HangingRootBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(GROW_IN) == 0 && canLengthen(level, pos)) {
            level.setBlockAndUpdate(pos.below(), defaultBlockState());
        }
    }

    /** Whether the root at {@code pos} is the open end of a strand shorter than {@link #LONGEST} that hangs from a solid block. */
    boolean canLengthen(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        if (below.getY() < level.getMinBuildHeight() || !level.isEmptyBlock(below)) return false;
        BlockPos.MutableBlockPos p = pos.mutable();
        int length = 1;
        while (level.getBlockState(p.move(Direction.UP)).is(this)) {
            if (++length >= LONGEST) return false;
        }
        return level.getBlockState(p).isFaceSturdy(level, p, Direction.DOWN);
    }
}
