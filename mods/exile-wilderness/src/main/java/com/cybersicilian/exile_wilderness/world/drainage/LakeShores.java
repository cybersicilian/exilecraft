package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lake shores where the land past a lake is lower than its water (Ian, 2026-12-04: "your bodies of water have straight
 * edges and are shit"). A lake stands at its planned brim, read from a 32-block grid, so in places its footprint ends
 * over ground that falls away; the carving used to hold it there with a one-block wall straight down. Here the land
 * rises to meet it instead: the column beside the water comes up level with the water's top, and each block further
 * out falls one to two blocks lower (the seed's noise picks the slope), out to {@link #REACH}, so the lake sits in a
 * sloped rim of its own ground. Each column depends only on the plan and its own ground, so neighbouring chunks agree.
 */
final class LakeShores {
    /** How far out a shore slopes, in blocks; the plan is painted at least this far past a chunk. */
    static final int REACH = 6;
    /** The most a shore column is raised: past that the drop is a cliff the land made, not the lake. */
    private static final int MOST = 40;

    private LakeShores() {
    }

    static int raise(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int raised = 0;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = cols.index(x, z);
                if (cols.level[k] != DrainagePlan.DRY || cols.lake[k] != DrainagePlan.DRY) {
                    continue; // the water's own columns are Carve's
                }
                int target = target(cols, x, z);
                if (target == Integer.MIN_VALUE) {
                    continue;
                }
                Carve.Ground g = Carve.Ground.read(level, x, z, m);
                if (g.wet() || g.top() >= target || target - g.top() > MOST) {
                    continue;
                }
                if (fill(level, x, z, g.top(), target, m)) {
                    raised++;
                }
            }
        }
        return raised;
    }

    /** The height the nearest lake asks this column's ground to stand at, the highest of any in reach; MIN_VALUE for none. */
    private static int target(Channel.Columns cols, int x, int z) {
        double slope = 1 + Seeded.noise(0x5A0E5L, x / 11.0, z / 11.0, 0x5A3);
        int best = Integer.MIN_VALUE;
        for (int oz = -REACH; oz <= REACH; oz++) {
            for (int ox = -REACH; ox <= REACH; ox++) {
                double d = Math.hypot(ox, oz);
                if (d < 1 || d > REACH + 0.5) {
                    continue;
                }
                int k = cols.index(x + ox, z + oz);
                if (k < 0 || cols.lake[k] == DrainagePlan.DRY) {
                    continue;
                }
                best = Math.max(best, cols.lake[k] - (int) Math.floor((d - 1) * slope));
            }
        }
        return best;
    }

    /**
     * Builds the column up from its ground at top to target with the ground it stands on (dirt under grass, else the
     * same block), its surface block moved up on top and a snow layer kept over it. False where a tree or anything
     * built is in the way.
     */
    private static boolean fill(WorldGenLevel level, int x, int z, int top, int target, BlockPos.MutableBlockPos m) {
        for (int y = top + 1; y <= target + 1; y++) {
            BlockState s = level.getBlockState(m.set(x, y, z));
            if (s.is(BlockTags.LOGS) || !Carve.natural(s) || !s.getFluidState().isEmpty()) {
                return false;
            }
        }
        BlockState surface = level.getBlockState(m.set(x, top, z));
        BlockState cover = level.getBlockState(m.set(x, top + 1, z));
        BlockState body = surface.is(BlockTags.DIRT) || surface.is(BlockTags.SNOW) ? Blocks.DIRT.defaultBlockState() : surface;
        for (int y = top; y < target; y++) {
            level.setBlock(m.set(x, y, z), body, 2);
        }
        level.setBlock(m.set(x, target, z), surface, 2);
        level.setBlock(m.set(x, target + 1, z), cover.is(Blocks.SNOW) ? cover : Blocks.AIR.defaultBlockState(), 2);
        return true;
    }
}
