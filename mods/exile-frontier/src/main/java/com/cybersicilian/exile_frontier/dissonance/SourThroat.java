package com.cybersicilian.exile_frontier.dissonance;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A throat: the way on from the floor of a sour rift or chasm into whatever cave lies under it (Ian, 2026-12-14: the
 * Dissonance's "chasms ... don't connect to lower levels"). A rift's floor and a chasm's arteries were drawn from a
 * seed alone, so they met a cave only by luck and most ended in a wall. A throat looks at the ground that is really
 * there: from a point on the floor it finds the largest open cave within {@link #RADIUS} columns and {@code reach}
 * blocks down, bores a crooked tube to it and lines the tube, with a vein bulb here and there to light the drop.
 * Where no cave lies in reach it does nothing.
 *
 * <p>It reads and writes only inside {@code box}, so a structure piece can call it for one chunk and a feature for its
 * three by three. Water and lava are never let in: a block that touches a fluid is left standing.
 */
final class SourThroat {
    /** How far to either side of the mouth a cave may lie. */
    static final int RADIUS = 7;
    private static final Direction[] FACES = Direction.values();
    private static final ResourceLocation BURROW = ResourceLocation.parse("exile_wilderness:burrow");

    /** The lining at a block; {@code down} is 0 at the mouth and 1 where the throat meets the cave. */
    @FunctionalInterface
    interface Lining {
        BlockState at(int x, int y, int z, double down);
    }

    /** Air that belongs to the caller's own hollow, and so is no cave to bore toward. */
    @FunctionalInterface
    interface Own {
        boolean holds(int x, int y, int z);
    }

    private SourThroat() {
    }

    /**
     * Bores from {@code (fx, fy, fz)} to the best cave found between {@code fy + above} and {@code fy - reach}.
     *
     * @return whether a cave was found and joined
     */
    static boolean open(WorldGenLevel level, BoundingBox box, int fx, int fy, int fz, int above, int reach, long seed,
                        Own own, Lining lining) {
        int low = Math.max(Math.max(level.getMinBuildHeight() + 8, box.minY()), fy - reach);
        int x0 = Math.max(box.minX(), fx - RADIUS), x1 = Math.min(box.maxX(), fx + RADIUS);
        int z0 = Math.max(box.minZ(), fz - RADIUS), z1 = Math.min(box.maxZ(), fz + RADIUS);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        double best = Double.NEGATIVE_INFINITY;
        int tx = 0, ty = 0, tz = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int run = 0, air = 0, top = Integer.MIN_VALUE;
                for (int y = Math.min(fy + above, box.maxY()); y >= low; y--) {
                    BlockState s = level.getBlockState(p.set(x, y, z));
                    if (s.isAir() && !own.holds(x, y, z)) {
                        air++;
                        if (air >= 24 && top != Integer.MIN_VALUE) break;
                        if (++run == 3 && top == Integer.MIN_VALUE) top = y + 1;  // the middle of the first tall gap
                    } else {
                        run = 0;
                    }
                }
                if (top == Integer.MIN_VALUE) continue;
                // A big cave is worth a longer bore; a pocket is not.
                double score = Math.min(air, 24) * 2.0 - Math.abs(x - fx) - Math.abs(z - fz) - Math.abs(fy - top);
                if (score > best) {
                    best = score;
                    tx = x;
                    ty = top;
                    tz = z;
                }
            }
        }
        if (best == Double.NEGATIVE_INFINITY) return false;

        RandomSource r = RandomSource.create(seed);
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.max(1, Mth.ceil(length / 0.7));
        double phase = r.nextDouble() * Mth.TWO_PI, crook = Math.min(2.2, length / 8);
        LongOpenHashSet hollow = new LongOpenHashSet();
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps;
            double sway = Math.sin(Math.PI * f) * crook;  // crooked in the middle, true at both ends
            double mx = fx + 0.5 + dx * f + Math.cos(phase + f * 4.0) * sway;
            double my = fy + 0.5 + dy * f;
            double mz = fz + 0.5 + dz * f + Math.sin(phase + f * 4.0) * sway;
            double radius = 1.7 + 0.5 * Math.sin(phase + f * 9.0);
            for (int x = Mth.floor(mx - radius); x <= Mth.floor(mx + radius); x++) {
                for (int y = Mth.floor(my - radius); y <= Mth.floor(my + radius); y++) {
                    for (int z = Mth.floor(mz - radius); z <= Mth.floor(mz + radius); z++) {
                        double ex = x + 0.5 - mx, ey = y + 0.5 - my, ez = z + 0.5 - mz;
                        if (ex * ex + ey * ey + ez * ez > radius * radius || !inside(box, x, y, z)) continue;
                        p.set(x, y, z);
                        BlockState here = level.getBlockState(p);
                        if (here.isAir()) {
                            hollow.add(p.asLong());
                            continue;
                        }
                        if (protectedBlock(here) || touchesFluid(level, x, y, z, q)) continue;
                        hollow.add(p.asLong());
                    }
                }
            }
        }
        // A protected obstruction can split the proposed tube. Verify the route before any writes.
        long mouth = BlockPos.asLong(fx, fy, fz);
        if (!hollow.contains(mouth)) return false;
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet connected = new LongOpenHashSet();
        connected.add(mouth);
        queue.enqueue(mouth);
        while (!queue.isEmpty()) {
            long cell = queue.dequeueLong();
            for (Direction face : FACES) {
                long next = BlockPos.offset(cell, face);
                if (hollow.contains(next) && connected.add(next)) queue.enqueue(next);
            }
        }
        if (!connected.contains(BlockPos.asLong(tx, ty, tz))) return false;
        for (long cell : connected) {
            p.set(BlockPos.of(cell));
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        LongOpenHashSet seen = new LongOpenHashSet();
        // Line what now looks into the tube.
        BlockState bulb = SourVeins.VEIN_BULB.get().defaultBlockState();
        double span = Math.max(1, Math.abs(dy));
        for (long at : connected) {
            int hx = BlockPos.getX(at), hy = BlockPos.getY(at), hz = BlockPos.getZ(at);
            for (Direction d : FACES) {
                int x = hx + d.getStepX(), y = hy + d.getStepY(), z = hz + d.getStepZ();
                if (!inside(box, x, y, z) || hollow.contains(BlockPos.asLong(x, y, z))) continue;
                p.set(x, y, z);
                BlockState here = level.getBlockState(p);
                if (!seen.add(p.asLong()) || !here.isSolid() || protectedBlock(here) || here.is(bulb.getBlock())) continue;
                boolean light = Math.floorMod(Mth.getSeed(x, y, z) >> 8, 13) == 0;
                level.setBlock(p, light ? bulb : lining.at(x, y, z, Mth.clamp((fy - y) / span, 0, 1)), 2);
            }
        }
        return true;
    }

    private static boolean inside(BoundingBox box, int x, int y, int z) {
        return x >= box.minX() && x <= box.maxX() && y >= box.minY() && y <= box.maxY() && z >= box.minZ() && z <= box.maxZ();
    }

    private static boolean protectedBlock(BlockState state) {
        return state.hasBlockEntity() || state.is(Blocks.BEDROCK) || state.is(Blocks.PACKED_MUD)
                || !state.getFluidState().isEmpty() || BURROW.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    private static boolean touchesFluid(WorldGenLevel level, int x, int y, int z, BlockPos.MutableBlockPos q) {
        for (Direction d : FACES) {
            if (!level.getFluidState(q.set(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())).isEmpty()) return true;
        }
        return false;
    }
}
