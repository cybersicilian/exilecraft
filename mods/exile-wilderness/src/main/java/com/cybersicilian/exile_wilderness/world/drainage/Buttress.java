package com.cybersicilian.exile_wilderness.world.drainage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A sloped bank round a tall levee. {@link Carve} seals water against open air with a column of local ground down to
 * the ground; where the land beside a waterfall's curtain or a stream's lip falls away, that column stood free as a
 * one-block pillar of dirt from the bank to the top of the fall (Ian, 2026-12-10, "dirt pillars bracketing the
 * waterfall"). Round such a post the ground is heaped one block lower for each block out, a cone of the same ground
 * that reaches the land, so the seal reads as the end of a bank. Planned water's own columns are never filled, and only
 * open blocks (air, plants, snow) are; dirt under open sky is topped with grass.
 */
final class Buttress {
    /** A post this many blocks tall over the ground beside it, or more, gets a bank. */
    static final int POST = 3;
    /** Only levees no deeper than this (a stream's or a spill's) are banked; a lake's rims are LakeShores'. */
    static final int MOST = 8;
    /** How many blocks deep the bank fills under each step before it meets the ground. */
    private static final int DEEPEST = 9;

    /** Whether the plan puts water in a column. */
    @FunctionalInterface
    interface Planned {
        boolean at(int x, int z);
    }

    private Buttress() {
    }

    /** Banks the post whose top is (x, top, z) and that stands height blocks over the ground, with bank's block. */
    static void round(WorldGenLevel level, int x, int top, int z, int height, BlockState bank, Planned planned,
                      BlockPos.MutableBlockPos at) {
        int reach = height - 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int r = Math.abs(dx) + Math.abs(dz);
                if (r == 0 || r > reach || planned.at(x + dx, z + dz)) {
                    continue;
                }
                fill(level, x + dx, top - r, z + dz, bank, at);
            }
        }
    }

    /** Fills a column of open blocks from y down to the ground, grass on top where it lies under open sky. */
    private static void fill(WorldGenLevel level, int x, int y, int z, BlockState bank, BlockPos.MutableBlockPos at) {
        int filled = 0;
        for (int fy = y; filled < DEEPEST && open(level.getBlockState(at.set(x, fy, z))); fy--) {
            level.setBlock(at, bank, 2);
            filled++;
        }
        if (filled > 0 && bank.is(Blocks.DIRT) && level.getBlockState(at.set(x, y + 1, z)).isAir()) {
            level.setBlock(at.set(x, y, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
    }

    /** Air, a plant, snow: what the bank may fill. Never water, which would cut a stream off. */
    private static boolean open(BlockState s) {
        return s.getFluidState().isEmpty() && (s.isAir() || s.canBeReplaced());
    }
}
