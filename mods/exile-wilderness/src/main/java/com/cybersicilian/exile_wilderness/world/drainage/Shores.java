package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.SpillPlan;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Dresses a carved stream's shores so they read as water that has run there a long time: gravel and sand bars along
 * the edges of wide reaches and islands in their middles, gravel and coarse dirt at the waterline, grass back over cut
 * dirt, and plants on the banks (grass and ferns, sugar cane where it's warm), lily pads on slow wide water, seagrass
 * in deep pools. Never on a spill, never into anything built. Each column depends on the painted plan (distances
 * worked out over the whole painted box) and its own ground, so neighbouring chunks agree.
 */
final class Shores {
    /** Farthest the distance to a bank or to the water is worked out: as far as the plan is painted past a chunk. */
    private static final int FAR = SpillPlan.REACH;
    /** The noise past which a bar grows in from the bank, and an island stands mid-stream. */
    private static final double BAR = 0.68;
    private static final double ISLE = 0.78;
    private static final int[] DX = {1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 1, -1};

    private Shores() {
    }

    static void dress(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols, SpillPlan sheet) {
        int[] toBank = distance(cols, true);
        int[] toWater = distance(cols, false);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int k = cols.index(x, z);
                if (stream(cols, k)) {
                    if (sheet.amount()[k] == 0) {
                        water(level, cols, sheet, toBank, k, x, z, m);
                    }
                    continue;
                }
                tidy(level, cols, x, z, m);
                if (cols.lake[k] == DrainagePlan.DRY && toWater[k] <= 2) {
                    bank(level, toWater[k], x, z, m);
                }
            }
        }
    }

    /** A stream column: a bar or island where the reach is wide and slow (no step near), else lily pads and seagrass. */
    private static void water(WorldGenLevel level, Channel.Columns cols, SpillPlan sheet, int[] toBank, int k, int x,
                              int z, BlockPos.MutableBlockPos m) {
        int top = cols.level[k];
        BlockState surface = level.getBlockState(m.set(x, top, z));
        if (!surface.getFluidState().isSource() || !surface.getFluidState().is(FluidTags.WATER)
                || !level.getBlockState(m.set(x, top + 1, z)).isAir()) {
            return; // not open water where the plan put it (a tunnel, ice, a dip it fell into)
        }
        int widest = 0;
        boolean flat = true;
        for (int oz = -2; oz <= 2; oz++) {
            for (int ox = -2; ox <= 2; ox++) {
                int nk = cols.index(x + ox, z + oz);
                if (nk >= 0) {
                    widest = Math.max(widest, toBank[nk]);
                    flat &= !stream(cols, nk) || cols.level[nk] == top && sheet.amount()[nk] == 0;
                }
            }
        }
        double bar = Seeded.noise(0x5A4D, x / 5.0, z / 5.0, 0xBA);
        double isle = Seeded.noise(0x5A4D, x / 7.0, z / 7.0, 0x15);
        long h = Seeded.hash(0x5A4D, x, z, 0x5E);
        BlockState grit = Seeded.unit(Seeded.mix(h, 1)) < 0.35 || level.getBlockState(m.set(x, top - 3, z)).is(BlockTags.SAND)
                ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
        // A bar grows in from the bank, deeper where the noise is stronger; an island holds the middle. Bars stop
        // two short of the middle and islands start one short of it, so water always runs between.
        int barDepth = Math.min(Math.max(1, widest - 3), 1 + (int) ((bar - BAR) * 12));
        boolean isBar = widest >= 3 && bar > BAR && toBank[k] <= barDepth;
        boolean isIsle = toBank[k] >= Math.max(3, widest - 1) && isle > ISLE;
        if (flat && (isBar || isIsle)) {
            fill(level, x, top, z, grit, m);
            if (isIsle && toBank[k] >= 4 && isle > ISLE + 0.08) { // an island's crown stands clear, grassed
                level.setBlock(m.set(x, top + 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                if (Seeded.unit(Seeded.mix(h, 2)) < 0.4) {
                    level.setBlock(m.set(x, top + 2, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
                }
            }
            return;
        }
        double warmth = level.getBiome(m.set(x, top, z)).value().getBaseTemperature();
        if (flat && toBank[k] >= 2 && warmth >= 0.5 && Seeded.unit(Seeded.mix(h, 3)) < 0.06) {
            level.setBlock(m.set(x, top + 1, z), Blocks.LILY_PAD.defaultBlockState(), 2);
        }
        if (cols.depth[k] >= 3 && Seeded.unit(Seeded.mix(h, 4)) < 0.3) {
            int y = top;
            while (y > top - 8 && level.getFluidState(m.set(x, y - 1, z)).is(FluidTags.WATER)) {
                y--;
            }
            BlockState bed = level.getBlockState(m.set(x, y - 1, z));
            if (y < top && bed.getFluidState().isEmpty() && bed.isFaceSturdy(level, m, Direction.UP)) {
                level.setBlock(m.set(x, y, z), Blocks.SEAGRASS.defaultBlockState(), 2);
            }
        }
    }

    /** Fills a stream column from its top down to its bed with a bar's grit. */
    private static void fill(WorldGenLevel level, int x, int top, int z, BlockState grit, BlockPos.MutableBlockPos m) {
        for (int y = top; y > top - 8 && level.getFluidState(m.set(x, y, z)).is(FluidTags.WATER); y--) {
            level.setBlock(m, grit, 2);
        }
    }

    /** A bank column within two of the water: grit at a low waterline, grass back over cut dirt, then plants. */
    private static void bank(WorldGenLevel level, int out, int x, int z, BlockPos.MutableBlockPos m) {
        Carve.Ground g = Carve.Ground.read(level, x, z, m);
        int top = g.top();
        if (g.wet() || !level.getBlockState(m.set(x, top + 1, z)).isAir()) {
            return;
        }
        BlockState ground = level.getBlockState(m.set(x, top, z));
        long h = Seeded.hash(0x5A4D, x, z, 0xB4);
        boolean waterline = out == 1 && besideWater(level, x, top, z, m);
        if (waterline && (ground.is(BlockTags.DIRT) || ground.is(Blocks.GRASS_BLOCK))) {
            double patch = Seeded.noise(0x5A4D, x / 4.0, z / 4.0, 0x6A);
            if (patch > 0.7) {
                level.setBlock(m.set(x, top, z), Blocks.GRAVEL.defaultBlockState(), 2);
                return;
            }
            if (patch < 0.22) {
                level.setBlock(m.set(x, top, z), Blocks.COARSE_DIRT.defaultBlockState(), 2);
                return;
            }
        }
        if (ground.is(Blocks.DIRT)) { // a levee or a cut left bare: grass it over
            level.setBlock(m.set(x, top, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            ground = Blocks.GRASS_BLOCK.defaultBlockState();
        }
        double warmth = level.getBiome(m.set(x, top + 1, z)).value().getBaseTemperature();
        if (warmth < 0.15) {
            return; // frozen ground grows nothing by the water
        }
        double roll = Seeded.unit(Seeded.mix(h, 1)) * out;
        boolean soil = ground.is(Blocks.GRASS_BLOCK) || ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND);
        if (waterline && warmth >= 0.8 && soil && roll < 0.25) {
            int tall = 1 + Seeded.index(Seeded.mix(h, 2), 3);
            for (int y = top + 1; y <= top + tall && level.getBlockState(m.set(x, y, z)).isAir(); y++) {
                level.setBlock(m, Blocks.SUGAR_CANE.defaultBlockState(), 2);
            }
            return;
        }
        if (!ground.is(Blocks.GRASS_BLOCK)) {
            return;
        }
        if (roll < 0.3) {
            level.setBlock(m.set(x, top + 1, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
        } else if (roll < 0.4) {
            level.setBlock(m.set(x, top + 1, z), Blocks.FERN.defaultBlockState(), 2);
        } else if (roll < 0.5 && level.getBlockState(m.set(x, top + 2, z)).isAir()) {
            DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), m.set(x, top + 1, z), 2);
        }
    }

    /**
     * A shore takes its water's climate (#2218): within two blocks of planned water, a cactus stays only where the
     * water's own biome is dry, and a snow layer only where it is cold enough to snow at the water. A biome edge (or
     * the height a lake's rim was raised to) had left cactus and snow on the sand of a warm swamp's lake.
     */
    private static void tidy(WorldGenLevel level, Channel.Columns cols, int x, int z, BlockPos.MutableBlockPos m) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        BlockState s = level.getBlockState(m.set(x, y, z));
        boolean cactus = s.is(Blocks.CACTUS);
        if (!cactus && !s.is(Blocks.SNOW)) {
            return;
        }
        int water = nearestWater(cols, x, z);
        if (water < 0) {
            return;
        }
        int wx = water % cols.w + cols.x0, wz = water / cols.w + cols.z0;
        int top = cols.lake[water] != DrainagePlan.DRY ? cols.lake[water] : cols.level[water];
        Biome biome = level.getBiome(m.set(wx, top, wz)).value();
        if (cactus && biome.hasPrecipitation()) {
            for (; level.getBlockState(m.set(x, y, z)).is(Blocks.CACTUS); y--) {
                level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
            }
        } else if (!cactus && !biome.coldEnoughToSnow(m.set(wx, top, wz))) {
            level.setBlock(m.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** The nearest planned water column (lake or stream, its own first) within two blocks, nearest ring first, or -1. */
    private static int nearestWater(Channel.Columns cols, int x, int z) {
        for (int r = 0; r <= 2; r++) {
            for (int oz = -r; oz <= r; oz++) {
                for (int ox = -r; ox <= r; ox++) {
                    if (Math.max(Math.abs(ox), Math.abs(oz)) != r) {
                        continue;
                    }
                    int k = cols.index(x + ox, z + oz);
                    if (k >= 0 && (cols.level[k] != DrainagePlan.DRY || cols.lake[k] != DrainagePlan.DRY)) {
                        return k;
                    }
                }
            }
        }
        return -1;
    }

    private static boolean besideWater(WorldGenLevel level, int x, int y, int z, BlockPos.MutableBlockPos m) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(m.set(x, y, z).move(d)).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Each column's steps (four ways) to the nearest bank (toBank: from a stream column to ground off it) or to the
     * nearest stream (from ground to the water), up to {@link #FAR}; 0 on the far side of that.
     */
    private static int[] distance(Channel.Columns cols, boolean toBank) {
        int n = cols.w * cols.h;
        int[] dist = new int[n];
        Arrays.fill(dist, FAR + 1);
        IntArrayList queue = new IntArrayList();
        for (int k = 0; k < n; k++) {
            if (stream(cols, k) != toBank) {
                dist[k] = 0;
                queue.add(k);
            }
        }
        for (int q = 0; q < queue.size(); q++) {
            int k = queue.getInt(q);
            if (dist[k] >= FAR) {
                continue;
            }
            for (int d = 0; d < 4; d++) {
                int x = k % cols.w + DX[d];
                int z = k / cols.w + DZ[d];
                if (x < 0 || z < 0 || x >= cols.w || z >= cols.h) {
                    continue;
                }
                int nk = z * cols.w + x;
                if (dist[nk] > dist[k] + 1) {
                    dist[nk] = dist[k] + 1;
                    queue.add(nk);
                }
            }
        }
        return dist;
    }

    private static boolean stream(Channel.Columns cols, int k) {
        return cols.level[k] != DrainagePlan.DRY && cols.lake[k] == DrainagePlan.DRY;
    }
}
