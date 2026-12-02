package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import it.unimi.dsi.fastutil.ints.IntArrayList;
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
 * <p>Worked out over the painted plan, never the ground, so a sheet that crosses a chunk edge is the same on both
 * sides; the plan must be painted {@link #REACH} blocks past the chunk.
 */
final class Spill {
    /** How far past a chunk the plan must be painted: a sheet runs seven blocks, plus the step it falls from. */
    static final int REACH = 8;
    /** A fall: the column takes a curtain from the upper water's top down to its own. */
    private static final byte FALL = 8;
    private static final int[] DX = {1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 1, -1};

    private Spill() {
    }

    /**
     * Per column of the painted box, what spills over its water: 0 nothing, 1 to 7 a sheet of that amount, {@link
     * #FALL} a curtain from the higher water beside it, whose top goes in from.
     */
    record Sheet(byte[] amount, int[] from) {
    }

    static Sheet of(Channel.Columns cols) {
        int n = cols.w * cols.h;
        byte[] amount = new byte[n];
        int[] from = new int[n];
        IntArrayList[] queue = new IntArrayList[FALL + 1];
        for (int a = 0; a <= FALL; a++) {
            queue[a] = new IntArrayList();
        }
        for (int k = 0; k < n; k++) {
            if (!stream(cols, k)) {
                continue;
            }
            int up = Integer.MIN_VALUE;
            for (int d = 0; d < 4; d++) {
                int nk = beside(cols, k, d);
                if (nk >= 0 && stream(cols, nk) && cols.level[nk] > cols.level[k]) {
                    up = Math.max(up, cols.level[nk]);
                }
            }
            if (up != Integer.MIN_VALUE) {
                amount[k] = up - cols.level[k] >= 2 ? FALL : 7;
                from[k] = up;
                queue[amount[k]].add(k);
            }
        }
        for (int a = FALL; a >= 2; a--) { // fullest first, so each column keeps its fullest neighbour's amount less one
            for (int q = 0; q < queue[a].size(); q++) {
                int k = queue[a].getInt(q);
                if (amount[k] != a) {
                    continue;
                }
                for (int d = 0; d < 4; d++) {
                    int nk = beside(cols, k, d);
                    if (nk >= 0 && stream(cols, nk) && cols.level[nk] == cols.level[k] && amount[nk] < a - 1) {
                        amount[nk] = (byte) (a - 1);
                        queue[a - 1].add(nk);
                    }
                }
            }
        }
        return new Sheet(amount, from);
    }

    /**
     * Lays the chunk's spills over water whose top stands where the plan put it (open, unfrozen); each block set is
     * handed to placed, for its banks. Returns how many columns spill.
     */
    static int place(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols, Sheet sheet,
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
                if (a < FALL) {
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

    private static boolean stream(Channel.Columns cols, int k) {
        return cols.level[k] != DrainagePlan.DRY && cols.lake[k] == DrainagePlan.DRY;
    }

    private static int beside(Channel.Columns cols, int k, int d) {
        int x = k % cols.w + DX[d];
        int z = k / cols.w + DZ[d];
        return x < 0 || z < 0 || x >= cols.w || z >= cols.h ? -1 : z * cols.w + x;
    }
}
