package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Reach;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The valley's sides: beside an open stream the land is cut down to the shape its reach gives it
 * ({@link Channel.Columns#bank}): about a block a block on a straight run; through a bend a steeper cut bank on the
 * outside and, on the inside, a floodplain level with the water before the ground rises gently. Ground already lower
 * than that is left as it is, so this only opens a valley through ground that stands over the stream; a column is
 * lowered no more than tunnel_cover blocks at the water's edge, less further out and nothing at the valley's rim
 * (higher ground keeps its height over that, a gorge's wall, and the cut meets the land without a step), never under a tree, never into
 * anything built, and never where it would let a pond out. Each column depends only on the plan and its own ground,
 * so neighbouring chunks agree.
 */
final class Banks {
    private Banks() {
    }

    static int slope(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols, DrainageConfig config) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int cut = 0;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = cols.index(x, z);
                int bank = cols.bank[k];
                if (bank == DrainagePlan.DRY || cols.level[k] != DrainagePlan.DRY || cols.lake[k] != DrainagePlan.DRY) {
                    continue; // no stream near, or the channel's own column (Carve's)
                }
                Carve.Ground g = Carve.Ground.read(level, x, z, m);
                int top = g.top();
                // Cut at most tunnel_cover by the water, less further out, nothing at the valley's rim: higher ground
                // keeps its height over that (a gorge's wall), and the cut meets the untouched land without a step.
                int most = (int) Math.round(config.tunnelCover() * (1 - cols.off[k] / (Reach.BANK + 1.0)));
                int to = Math.max(bank, top - most);
                if (g.wet() || top <= to) {
                    continue; // under water, or already as low as it may be cut
                }
                if (cutColumn(level, x, z, to, top, m)) {
                    cut++;
                }
            }
        }
        return cut;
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
        if (Carve.plant(level.getBlockState(m.set(x, top + 2, z)))) {
            level.setBlock(m, Blocks.AIR.defaultBlockState(), 2); // a tall plant's top half, left hanging
        }
        level.setBlock(m.set(x, bank, z), surface, 2);
        return true;
    }
}
