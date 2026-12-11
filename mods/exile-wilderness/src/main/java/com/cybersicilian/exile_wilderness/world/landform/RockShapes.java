package com.cybersicilian.exile_wilderness.world.landform;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

/** The landforms of bare rock (#1783, #1671's column): terraces, a stand of columns, and flowstone in a cave. */
final class RockShapes {
    /** Blocks between the centres of neighbouring columns. */
    private static final double COLUMN = 3;
    /** How far a terrace builds down to low ground, and a column down to the sea bed. */
    private static final int FOOT = 14;

    private RockShapes() {
    }

    /**
     * Stepped pools: a mound of {@code height} steps, each a ring split into basins by rims of {@code body} one block
     * high, floored with {@code inner} and filled with fluid, the spring's own pool on top. A basin's rim is wherever it
     * meets a lower step or the next basin, so no pool can spill; ground higher than a step stands as its bank.
     */
    static void terraces(LandformFeature.Site s) {
        int steps = s.c.height().sample(s.random);
        int span = s.span;
        int size = 2 * span + 3;
        int[][] step = new int[size][size];
        int[][] basin = new int[size][size];
        double phase = s.random.nextDouble() * Math.PI * 2;
        for (int dx = -span - 1; dx <= span + 1; dx++) {
            for (int dz = -span - 1; dz <= span + 1; dz++) {
                double d = s.d(dx, dz);
                int t = d >= 1 || Math.max(Math.abs(dx), Math.abs(dz)) > span ? -1 : Math.min(steps - 1, (int) ((1 - d) * steps));
                int basins = t == steps - 1 ? 1 : 4 + 2 * (steps - 2 - t);
                double turn = (Math.atan2(dz, dx) + Math.PI) / (2 * Math.PI) + phase + t * 0.37;
                step[dx + span + 1][dz + span + 1] = t;
                basin[dx + span + 1][dz + span + 1] = (int) ((turn - Math.floor(turn)) * basins);
            }
        }
        for (int i = 1; i < size - 1; i++) {
            for (int j = 1; j < size - 1; j++) {
                int t = step[i][j];
                int px = s.x + i - span - 1;
                int pz = s.z + j - span - 1;
                int floor = s.y0 + t;
                if (t < 0 || s.ground(px, pz) > floor + 1) {
                    continue;
                }
                boolean rim = false;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    int ni = i + side.getStepX();
                    int nj = j + side.getStepZ();
                    rim |= step[ni][nj] < t || step[ni][nj] == t && basin[ni][nj] < basin[i][j];
                }
                for (int y = Math.max(s.ground(px, pz) + 1, floor - FOOT); y < floor; y++) {
                    BlockPos pos = new BlockPos(px, y, pz);
                    s.set(pos, s.pick(s.c.body(), pos));
                }
                BlockPos bed = new BlockPos(px, floor, pz);
                s.set(bed, s.pick(rim ? s.c.body() : s.c.inner(), bed));
                BlockPos pool = bed.above();
                s.set(pool, rim ? s.pick(s.c.body(), pool) : s.c.fluid().orElse(Blocks.AIR.defaultBlockState()));
                for (int y = 2; y <= 4; y++) {
                    if (!s.level.isEmptyBlock(bed.above(y))) {
                        s.set(bed.above(y), Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /**
     * A stand of columns, each a hexagon-ish tile of {@code body} rising to its own step, tallest in the middle and
     * down to the ground's level at the edge; {@code inner} caps the broken ones. They stand on the ground or the sea
     * bed, so a stand on a beach walks out into the water. Capped tops also carry any endemic plants ({@code finds}
     * specimens keyed by the cap block) and critters ({@code finds} critters, up to two per stand; #3275).
     */
    static void columns(LandformFeature.Site s) {
        int h = s.c.height().sample(s.random);
        long seed = s.random.nextLong();
        java.util.List<BlockPos> caps = new java.util.ArrayList<>();
        for (int dx = -s.span; dx <= s.span; dx++) {
            for (int dz = -s.span; dz <= s.span; dz++) {
                if (s.d(dx, dz) > 1) {
                    continue;
                }
                long tile = tile(seed, dx, dz);
                int cx = (int) (tile >> 32);
                int cz = (int) tile;
                double rise = h * Math.pow(Math.max(0, 1 - s.d(cx, cz)), 0.8) * (0.55 + 0.45 * Seeded.unit(Seeded.hash(seed, cx, cz, 2)));
                int top = s.y0 + (int) Math.round(rise);
                int px = s.x + dx;
                int pz = s.z + dz;
                boolean broken = Seeded.unit(Seeded.hash(seed, cx, cz, 3)) < s.c.innerChance();
                BlockState cap = null;
                for (int y = Math.max(s.ground(px, pz), top - h - FOOT); y <= top; y++) {
                    BlockPos pos = new BlockPos(px, y, pz);
                    BlockState placed = s.pick(broken && y == top ? s.c.inner() : s.c.body(), pos);
                    s.set(pos, placed);
                    if (broken && y == top) {
                        cap = placed;
                    }
                }
                BlockPos topPos = new BlockPos(px, top, pz);
                boolean placedEndemic = false;
                if (cap != null) {
                    caps.add(topPos);
                    BlockState endemic = s.c.finds().specimen(cap, s.random).orElse(null);
                    BlockPos above = topPos.above();
                    if (endemic != null && s.level.isEmptyBlock(above) && endemic.canSurvive(s.level, above)) {
                        s.set(above, endemic);
                        placedEndemic = true;
                    }
                }
                if (!placedEndemic) {
                    s.dress(px, pz, top + 1);
                }
            }
        }
        if (!caps.isEmpty()) {
            for (int tries = 0, placed = 0; tries < 4 && placed < 2; tries++) {
                BlockPos cap = caps.get(s.random.nextInt(caps.size()));
                if (s.c.finds().critter(s.level, s.random, cap)) {
                    placed++;
                }
            }
        }
    }

    /**
     * A natural arch (#1671): along one axis, a band of body {@code radius * 2} long and two or three wide, whose crown
     * stands {@code height} above the centre's ground and droops toward the ends; its two ends are legs built down to
     * the ground (to the sea bed on a coast), and beneath the band between them is open air. The band is a quarter of the
     * height thick, at least two blocks, so the gap is at least half the height. A few blocks are inner (a different
     * stone, or moss).
     */
    static void arch(LandformFeature.Site s) {
        boolean alongX = s.random.nextBoolean();
        int h = Math.max(6, s.c.height().sample(s.random));
        int band = Math.max(2, h / 4);
        int legs = Math.max(2, s.r / 3);
        int wide = s.r >= 6 ? 3 : 2;
        for (int t = -s.r; t <= s.r; t++) {
            double f = (double) t / s.r;
            int crown = s.y0 + h - (int) Math.round(h * 0.3 * f * f);
            boolean leg = Math.abs(t) > s.r - legs;
            for (int u = 0; u < wide; u++) {
                int px = alongX ? s.x + t : s.x + u - wide / 2;
                int pz = alongX ? s.z + u - wide / 2 : s.z + t;
                int from = leg ? Math.max(s.ground(px, pz), crown - h - FOOT) : crown - band + 1;
                for (int y = from; y <= crown; y++) {
                    BlockPos pos = new BlockPos(px, y, pz);
                    s.set(pos, s.random.nextFloat() < s.c.innerChance() ? s.pick(s.c.inner(), pos) : s.pick(s.c.body(), pos));
                }
                s.dress(px, pz, crown + 1);
            }
        }
    }

    /** The column tile a block belongs to: the nearest centre on a jittered hexagonal grid, packed as its offset. */
    private static long tile(long seed, int dx, int dz) {
        double rowHeight = COLUMN * Math.sqrt(3) / 2;
        int row = (int) Math.floor(dz / rowHeight);
        long best = 0;
        double bestD = Double.MAX_VALUE;
        for (int r = row - 1; r <= row + 2; r++) {
            double shift = (r & 1) * 0.5;
            int col = (int) Math.floor(dx / COLUMN - shift);
            for (int c = col - 1; c <= col + 2; c++) {
                double x = (c + shift + 0.3 * (Seeded.unit(Seeded.hash(seed, c, r, 0)) - 0.5)) * COLUMN;
                double z = (r + 0.3 * (Seeded.unit(Seeded.hash(seed, c, r, 1)) - 0.5)) * rowHeight;
                double d = (x - dx) * (x - dx) + (z - dz) * (z - dz);
                if (d < bestD) {
                    bestD = d;
                    best = (long) (int) Math.round(x) << 32 | (int) Math.round(z) & 0xFFFFFFFFL;
                }
            }
        }
        return best;
    }

    /**
     * Flowstone round a cave's floor, where the rock above or beside it is {@code host}: curtains of {@code body} down
     * the walls from the ceiling, columns where the ceiling is within {@code height}, and shallow pools set in the floor
     * on {@code inner}, with cave pearls (dripstone nubs) in them. Answers whether the cave took any.
     */
    static boolean flowstone(WorldGenLevel level, RandomSource random, LandformConfig c, BlockPos origin) {
        int r = c.radius().sample(random);
        int tallest = c.height().sample(random);
        boolean placed = false;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) {
                    continue;
                }
                BlockPos floor = floor(level, origin.offset(dx, 0, dz), tallest);
                BlockPos ceiling = floor == null ? null : ceiling(level, floor, tallest);
                if (ceiling == null || c.host().isPresent() && !level.getBlockState(ceiling).is(c.host().get())) {
                    continue;
                }
                int gap = ceiling.getY() - floor.getY() - 1;
                int walls = walls(level, ceiling.below());
                if (walls > 0) {
                    int drop = Math.min(gap, 1 + random.nextInt(Math.max(1, gap)));
                    for (int k = 1; k <= drop; k++) {
                        set(level, random, c, ceiling.below(k));
                    }
                } else if (gap >= 3 && random.nextFloat() < c.innerChance()) {
                    for (int k = 1; k <= gap; k++) {
                        set(level, random, c, ceiling.below(k));
                    }
                } else if (random.nextFloat() < c.innerChance() * 3 && walls(level, floor) == 4) {
                    pool(level, random, c, floor);
                } else {
                    continue;
                }
                placed = true;
            }
        }
        return placed;
    }

    /** A one-block pool sunk in the floor, sometimes with a cave pearl in it. */
    private static void pool(WorldGenLevel level, RandomSource random, LandformConfig c, BlockPos floor) {
        BlockPos bed = floor.below();
        level.setBlock(bed, c.inner().getState(random, bed), 2);
        boolean pearl = random.nextInt(3) == 0;
        level.setBlock(floor, pearl ? Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP)
                .setValue(PointedDripstoneBlock.THICKNESS, DripstoneThickness.TIP)
                .setValue(PointedDripstoneBlock.WATERLOGGED, true) : c.fluid().orElse(Blocks.WATER.defaultBlockState()), 2);
    }

    private static void set(WorldGenLevel level, RandomSource random, LandformConfig c, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        if (here.isAir() || here.canBeReplaced()) {
            level.setBlock(pos, c.body().getState(random, pos), 2);
        }
    }

    /** The solid floor below (or at) a spot, within {@code reach}, with air on it; null when there is none. */
    private static BlockPos floor(WorldGenLevel level, BlockPos from, int reach) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int k = 0; k <= reach && level.isEmptyBlock(p); k++) {
            p.move(Direction.DOWN);
        }
        return level.getBlockState(p).blocksMotion() && level.isEmptyBlock(p.above()) ? p.immutable() : null;
    }

    private static BlockPos ceiling(WorldGenLevel level, BlockPos floor, int reach) {
        BlockPos.MutableBlockPos p = floor.mutable();
        for (int k = 0; k <= reach; k++) {
            p.move(Direction.UP);
            if (level.getBlockState(p).blocksMotion()) {
                return p.immutable();
            }
        }
        return null;
    }

    /** How many of a spot's four sides are solid. */
    private static int walls(WorldGenLevel level, BlockPos pos) {
        int n = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(side)).blocksMotion()) {
                n++;
            }
        }
        return n;
    }
}
