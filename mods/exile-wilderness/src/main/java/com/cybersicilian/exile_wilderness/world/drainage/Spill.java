package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.SpillPlan;
import java.util.function.LongConsumer;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where a stream steps down, its water spills over the lower reach rather than standing in a wall: a step of one
 * block runs on as a sheet of flowing water over the lower water, thinning a level a block as flowing water does, so
 * the surface slopes down the step; a step of two or more falls as a curtain to the lower water, whose landing runs
 * on as a sheet. Each sheet block holds the amount vanilla's own spreading would give it (one less than its fullest
 * neighbour), and flowing water over water never spreads, so none of it moves when the chunk wakes.
 *
 * <p>What spills where is worked out over the painted plan ({@link SpillPlan}), so a sheet that crosses a chunk edge
 * is the same on both sides.
 */
final class Spill {

    private Spill() {
    }

    /**
     * Lays the chunk's spills over water whose top stands where the plan put it (open, unfrozen); each block set is
     * handed to placed, for its banks. Returns how many columns spill.
     */
    static int place(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols, SpillPlan sheet,
                     LongPredicate surface, LongConsumer placed, BlockPos.MutableBlockPos m) {
        int count = 0;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = cols.index(x, z);
                int a = sheet.amount()[k];
                int top = cols.level[k];
                if (a == 0 || !surface.test(BlockPos.asLong(x, top, z))) {
                    continue;
                }
                int heading = Math.max(0, cols.flow[k]);
                if (a < SpillPlan.FALL) {
                    count += set(level, m.set(x, top + 1, z), water(8 - a, heading), placed) ? 1 : 0;
                    continue;
                }
                int up = sheet.from()[k];
                for (int y = top + 1; y < up; y++) {
                    if (!set(level, m.set(x, y, z), water(8, heading), placed)) {
                        break;
                    }
                }
                set(level, m.set(x, up, z), water(1, heading), placed);
                count++;
            }
        }
        return count;
    }

    /** Running water at a LiquidBlock level: 1 to 7 flowing (amount eight less the level), 8 falling. */
    private static BlockState water(int liquidLevel, int heading) {
        return WildBlocks.STREAM_WATER.get().defaultBlockState().setValue(LiquidBlock.LEVEL, liquidLevel)
                .setValue(StreamWaterBlock.FLOW, heading);
    }

    /** Sets water into open air only (never into ground or something built); true when it went in. */
    private static boolean set(WorldGenLevel level, BlockPos.MutableBlockPos m, BlockState water, LongConsumer placed) {
        BlockState s = level.getBlockState(m);
        if (!s.isAir() && !(s.canBeReplaced() && s.getFluidState().isEmpty())) {
            return false;
        }
        level.setBlock(m, water, 2);
        placed.accept(m.asLong());
        return true;
    }
}
