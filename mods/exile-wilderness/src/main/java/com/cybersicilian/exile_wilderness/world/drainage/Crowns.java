package com.cybersicilian.exile_wilderness.world.drainage;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a cut trunk held up. {@link Carve} clears a trunk rooted in a column it cuts, but a big tree's branches reach
 * over the neighbouring columns and stayed, a crown hanging over the river with no trunk or ground under it (Ian,
 * 2026-12-10). Here the branches joined to a felled trunk go too, and the leaves round them are left to fall: world
 * generation sets no neighbour updates, so a leaf keeps the distance it had beside a log that is gone and would never
 * decay. Each one near the felled wood is marked as far from any log and ticked; its tick reads the logs that remain,
 * so the leaves of a tree still standing beside the stream come back at once and only the orphaned crown decays.
 * Dynamic Trees' leaves are only ticked: their distance is their hydration, read by the leaves' cell kit, and a kit
 * may hold fewer steps than vanilla's seven (DT Terralith's poplar holds four, so 7 crashed the tick, 2026-12-11).
 * Their tick solves the hydration afresh from the branches still standing, so an orphaned crown falls all the same.
 */
final class Crowns {
    /** How far a branch may reach from the trunk it grew on, on each horizontal axis. */
    static final int REACH = 7;
    /** At most this many branch blocks a trunk takes with it, so a forest of joined crowns is not felled whole. */
    static final int MOST_WOOD = 512;
    /** Leaves this many steps from felled wood are re-read. */
    static final int LEAF_STEPS = 5;

    private Crowns() {
    }

    /** Fells the wood joined to the trunk blocks already cleared at felled, and lets its leaves fall. */
    static void fell(WorldGenLevel level, LongOpenHashSet felled, BlockPos.MutableBlockPos m) {
        if (felled.isEmpty()) {
            return;
        }
        LongOpenHashSet wood = new LongOpenHashSet();
        for (long seed : felled) {
            branches(level, seed, wood, m);
        }
        wood.addAll(felled);
        for (long p : wood) {
            if (Carve.trunk(level.getBlockState(m.set(p)))) {
                level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        dropLeaves(level, wood, m);
    }

    /** The trunk blocks joined to seed (every neighbour, diagonals too), within REACH of it and MOST_WOOD in all. */
    private static void branches(WorldGenLevel level, long seed, LongOpenHashSet wood, BlockPos.MutableBlockPos m) {
        int sx = BlockPos.getX(seed), sy = BlockPos.getY(seed), sz = BlockPos.getZ(seed);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        queue.enqueue(seed);
        int taken = 0;
        while (!queue.isEmpty() && taken < MOST_WOOD) {
            long p = queue.dequeueLong();
            int x = BlockPos.getX(p), y = BlockPos.getY(p), z = BlockPos.getZ(p);
            for (int dy = 0; dy <= 1; dy++) { // branches grow up and out, never back down into the ground
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int nx = x + dx, ny = y + dy, nz = z + dz;
                        if ((dx | dy | dz) == 0 || Math.abs(nx - sx) > REACH || Math.abs(nz - sz) > REACH || ny < sy) {
                            continue;
                        }
                        long n = BlockPos.asLong(nx, ny, nz);
                        if (!wood.contains(n) && Carve.trunk(level.getBlockState(m.set(n)))) {
                            wood.add(n);
                            queue.enqueue(n);
                            taken++;
                        }
                    }
                }
            }
        }
    }

    /** Marks the leaves near the felled wood as far from any log and ticks them, so the orphaned ones decay. */
    private static void dropLeaves(WorldGenLevel level, LongOpenHashSet wood, BlockPos.MutableBlockPos m) {
        LongOpenHashSet seen = new LongOpenHashSet(wood);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        for (long p : wood) {
            queue.enqueue(p);
        }
        for (int step = 0; step < LEAF_STEPS && !queue.isEmpty(); step++) {
            LongArrayFIFOQueue next = new LongArrayFIFOQueue();
            while (!queue.isEmpty()) {
                long p = queue.dequeueLong();
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                    long n = BlockPos.offset(p, d);
                    if (!seen.add(n)) {
                        continue;
                    }
                    BlockState s = level.getBlockState(m.set(n));
                    if (s.getBlock() instanceof LeavesBlock && s.hasProperty(LeavesBlock.DISTANCE)
                            && !s.getValue(LeavesBlock.PERSISTENT)) {
                        if (!Carve.treeMod(s)) {
                            level.setBlock(m, s.setValue(LeavesBlock.DISTANCE, LeavesBlock.DECAY_DISTANCE), 2);
                        }
                        level.scheduleTick(m, s.getBlock(), 1 + step);
                        next.enqueue(n);
                    }
                }
            }
            queue = next;
        }
    }
}
