package com.cybersicilian.exile_core.world;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A seep: where a buried fluid reaches the surface it shows as a small pool sunk flush into the ground, ringed by
 * spoiled earth, the way vanilla shows a lava pool rather than a pillar. Any worldgen feature that leaves a column of
 * fluid standing on the ground (Oritech's oil springs, through {@code mixin.compat.oritech.OilSpringSeepMixin}) calls
 * {@link #place} at the column's foot. Only vanilla blocks: the fluid's own block, coarse dirt and dead bushes.
 *
 * <p>The pool is contained before it is filled: every open side and floor of a pool cell gets ground, so nothing
 * spills when the chunk first ticks. The centre is always pool, so the shaft under it stays open to a pump.
 */
public final class Seeps {
    /** Tallest column cleared above the foot; Oritech's fountain is at most about 20. */
    private static final int MAX_COLUMN = 48;

    private Seeps() {}

    /**
     * Turn a fluid column standing on {@code foot} (the top ground block) into a seep of {@code fluid}.
     * Does nothing when {@code fluid} holds no fluid.
     */
    public static void place(WorldGenLevel level, BlockPos foot, BlockState fluid, RandomSource random) {
        if (fluid.getFluidState().isEmpty()) return;
        clearColumn(level, foot, fluid.getBlock());

        BlockState ground = groundBeside(level, foot);
        int radius = 1 + random.nextInt(2);
        Set<BlockPos> pool = poolCells(level, foot, radius, random);

        for (BlockPos p : pool) contain(level, p, pool, ground, fluid.getBlock());
        for (BlockPos p : pool) {
            level.setBlock(p, fluid, Block.UPDATE_CLIENTS);
            clearAbove(level, p);
        }
        stainRim(level, foot, radius + 2, pool, random);
    }

    private static void clearColumn(WorldGenLevel level, BlockPos foot, Block fluidBlock) {
        for (int i = 1; i <= MAX_COLUMN && level.getBlockState(foot.above(i)).is(fluidBlock); i++) {
            level.setBlock(foot.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The centre, plus ground cells around it at the same height with open sky, in a ragged disc. */
    private static Set<BlockPos> poolCells(WorldGenLevel level, BlockPos foot, int radius, RandomSource random) {
        Set<BlockPos> cells = new HashSet<>();
        cells.add(foot.immutable());
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx == 0 && dz == 0) continue;
                float reach = radius + 0.5f - random.nextFloat() * 0.9f;
                if (dx * dx + dz * dz > reach * reach) continue;
                BlockPos p = foot.offset(dx, 0, dz);
                if (isGround(level.getBlockState(p)) && isOpen(level.getBlockState(p.above()))) cells.add(p);
            }
        }
        return cells;
    }

    /** The column replaced the foot block, so the rim's ground is read beside it: sand stays sand, else coarse dirt. */
    private static BlockState groundBeside(WorldGenLevel level, BlockPos foot) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = level.getBlockState(foot.relative(d));
            if (s.is(BlockTags.SAND)) return s;
        }
        return Blocks.COARSE_DIRT.defaultBlockState();
    }

    /** Ground under and beside a pool cell wherever it would leak; the fluid's own shaft below stays open. */
    private static void contain(WorldGenLevel level, BlockPos p, Set<BlockPos> pool, BlockState ground, Block fluidBlock) {
        BlockState below = level.getBlockState(p.below());
        if (!isSolid(below) && !below.is(fluidBlock)) {
            level.setBlock(p.below(), ground, Block.UPDATE_CLIENTS);
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = p.relative(d);
            if (!pool.contains(n) && !isSolid(level.getBlockState(n))) level.setBlock(n, ground, Block.UPDATE_CLIENTS);
        }
    }

    /** Grass and flowers over a pool cell would float; take up to two blocks of them away. */
    private static void clearAbove(WorldGenLevel level, BlockPos p) {
        for (int i = 1; i <= 2; i++) {
            BlockState s = level.getBlockState(p.above(i));
            if (s.isAir() || !s.canBeReplaced() || !s.getFluidState().isEmpty()) return;
            level.setBlock(p.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Grass dies back to coarse dirt around the pool, thinning with distance; a few dead bushes stand in it. */
    private static void stainRim(WorldGenLevel level, BlockPos foot, int reach, Set<BlockPos> pool, RandomSource random) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > reach + 0.5) continue;
                int x = foot.getX() + dx, z = foot.getZ() + dz;
                BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z);
                if (Math.abs(top.getY() - foot.getY()) > 2 || pool.contains(top)) continue;
                BlockState s = level.getBlockState(top);
                boolean sand = s.is(BlockTags.SAND);
                if (!sand && !s.is(BlockTags.DIRT)) continue;
                if (random.nextFloat() > 1.1 - d / (reach + 1)) continue;
                if (!sand) level.setBlock(top, Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                BlockState above = level.getBlockState(top.above());
                if (!above.isAir() && above.canBeReplaced() && above.getFluidState().isEmpty()) {
                    level.setBlock(top.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    above = Blocks.AIR.defaultBlockState();
                }
                if (above.isAir() && random.nextFloat() < 0.12f) {
                    level.setBlock(top.above(), Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static boolean isGround(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND);
    }

    private static boolean isOpen(BlockState s) {
        return s.isAir() || (s.canBeReplaced() && s.getFluidState().isEmpty());
    }

    private static boolean isSolid(BlockState s) {
        return !s.isAir() && !s.canBeReplaced() && s.getFluidState().isEmpty();
    }
}
