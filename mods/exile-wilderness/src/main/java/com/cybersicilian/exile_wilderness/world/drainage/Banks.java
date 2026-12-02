package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sloped banks: beside an open stream the land steps down to it a block or two at a time (its ground a block or two over
 * the water's top beside it, one to two more for each block further off, the lean wandering so the sides read as
 * earth rather than stairs; ground no steeper than that is left as it is), so a cut through rising ground opens into a small valley instead of a slot.
 * A column is cut only where the stream beside it would run open (its ground no more than tunnel_cover over the water,
 * plus the slope's own rise), never under a tree, never into anything built, and never where it would let a pond out.
 * Each column depends only on the plan and its own ground, so neighbouring chunks agree.
 */
final class Banks {
    private Banks() {
    }

    /** How far past a chunk the plan must be painted for its banks: the widest valley side. */
    static int reach(DrainageConfig config) {
        return config.tunnelCover() + 1;
    }

    static int slope(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols, DrainageConfig config) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int reach = config.tunnelCover();
        int cut = 0;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = cols.index(x, z);
                if (cols.level[k] != DrainagePlan.DRY || cols.lake[k] != DrainagePlan.DRY) {
                    continue; // the channel's own columns are Carve's
                }
                long best = nearest(cols, x, z, reach);
                if (best == Long.MIN_VALUE) {
                    continue;
                }
                int water = (int) (best >> 32);
                int r = (int) best;
                Carve.Ground g = Carve.Ground.read(level, x, z, m);
                int top = g.top();
                int bank = water + rise(x, z, r);
                if (g.wet() || top <= bank || top - water > reach + r) {
                    continue; // under water, already low enough, or so high the stream beside it runs under ground
                }
                if (cutColumn(level, x, z, bank, top, m)) {
                    cut++;
                }
            }
        }
        return cut;
    }

    /**
     * The open stream column that sets this column's bank: the lowest water top plus distance among stream columns
     * within reach, packed as (water << 32 | distance); Long.MIN_VALUE when none is near.
     */
    private static long nearest(Channel.Columns cols, int x, int z, int reach) {
        int bestBank = Integer.MAX_VALUE;
        long best = Long.MIN_VALUE;
        for (int oz = -reach; oz <= reach; oz++) {
            for (int ox = -reach; ox <= reach; ox++) {
                int r = (int) Math.round(Math.hypot(ox, oz));
                if (r == 0 || r > reach) {
                    continue;
                }
                int k = cols.index(x + ox, z + oz);
                if (k < 0 || cols.level[k] == DrainagePlan.DRY || cols.lake[k] != DrainagePlan.DRY) {
                    continue;
                }
                int bank = cols.level[k] + r;
                if (bank < bestBank) {
                    bestBank = bank;
                    best = ((long) cols.level[k] << 32) | r;
                }
            }
        }
        return best;
    }

    /**
     * How far over the water a bank r blocks off stands: from about a block a block to two, wandering from place to
     * place, so only ground steeper than that is cut (a slot opened, not every slope stepped) and the sides don't
     * read as stairs; never under a block.
     */
    private static int rise(int x, int z, int r) {
        double lean = 0.9 + Seeded.noise(0xBA4C, x / 7.0, z / 7.0, 0x51);
        return Math.max(1, (int) Math.round(r * lean));
    }

    /** Lowers the column's ground from top to bank, keeping its surface block on top; false when it must be left. */
    private static boolean cutColumn(WorldGenLevel level, int x, int z, int bank, int top, BlockPos.MutableBlockPos m) {
        if (level.getBlockState(m.set(x, top + 1, z)).is(BlockTags.LOGS)) {
            return false; // a tree stands here
        }
        for (int y = bank + 1; y <= top + 1; y++) {
            if (!Carve.natural(level.getBlockState(m.set(x, y, z)))) {
                return false;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!level.getFluidState(m.set(x, y, z).move(d)).isEmpty()) {
                    return false; // a pond beside it would run out
                }
            }
        }
        BlockState surface = level.getBlockState(m.set(x, top, z));
        for (int y = bank + 1; y <= top + 1; y++) {
            level.setBlock(m.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(m.set(x, bank, z), surface, 2);
        return true;
    }
}
