package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_core.event.GiantTrees;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Builds a redwood of any size, for both world generation and saplings.
 *
 * <p>Width is the trunk's width at the base: 1, 3, 5 or 7. The trunk is a disc that tapers with height, flares at
 * the foot, and stands on buttress roots that run out and down into the ground. Branches start halfway up and end
 * in leaf clusters; a narrow crown tops the spire. An elder (width 7, hollow) is the living-wood landmark: a doorway
 * between two roots, a spiral stair up the hollow to a chamber with knot-hole windows, a root cellar below, and a
 * column of heartwood above the chamber.
 *
 * <p>Great and elder trees (width 5 and 7) are recorded with Exile Core's {@link GiantTrees}: felling one pays Logging
 * once, by its size, when a player breaks the last log of its foot; their logs pay no XP one by one (#71).
 *
 * <p>Everything stays within 16 blocks of the trunk's centre horizontally, so world generation never writes outside
 * the 3x3 chunks it is allowed to touch.
 */
public final class RedwoodShape {
    static final int REACH = 16;
    static final ResourceKey<LootTable> CHAMBER_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/elder_redwood_chamber"));
    static final ResourceKey<LootTable> CELLAR_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/elder_redwood_cellar"));

    private RedwoodShape() {
    }

    /** Heights (min, max) a sapling-grown tree of this width reaches. */
    public static int[] heightRange(int width) {
        return switch (width) {
            case 7 -> new int[] {120, 160};
            case 5 -> new int[] {80, 110};
            case 3 -> new int[] {45, 70};
            default -> new int[] {22, 32};
        };
    }

    /**
     * Grows a redwood whose trunk is centred on base (base is the lowest trunk block, standing on the ground).
     * Returns false and changes nothing if there isn't room.
     */
    public static boolean grow(LevelAccessor level, RandomSource rnd, BlockPos base, int width, int height, boolean hollow, boolean worldgen) {
        int top = level.getMaxBuildHeight() - 4;
        height = Math.min(height, top - base.getY());
        if (height < 12) {
            return false;
        }
        double r0 = width / 2.0;
        if (!room(level, base, width, height) || !grounded(level, base, r0)) {
            return false;
        }
        new Builder(level, rnd, base, width, height, hollow, worldgen).build();
        return true;
    }

    /** The column above the base must be clear (sampled), so a sapling can't grow through a roof. */
    private static boolean room(LevelAccessor level, BlockPos base, int width, int height) {
        int r = width / 2;
        for (int y = 1; y < height; y += 3) {
            for (int dx = -r; dx <= r; dx += Math.max(1, r)) {
                for (int dz = -r; dz <= r; dz += Math.max(1, r)) {
                    if (!canGrowInto(level.getBlockState(base.offset(dx, y, dz)))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean grounded(LevelAccessor level, BlockPos base, double r0) {
        BlockState below = level.getBlockState(base.below());
        return below.is(BlockTags.DIRT) || below.is(Blocks.PODZOL) || below.is(Blocks.COARSE_DIRT) || below.is(Blocks.MOSS_BLOCK);
    }

    static boolean canGrowInto(BlockState s) {
        return s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.REPLACEABLE_BY_TREES) || s.canBeReplaced()
                || s.is(WildBlocks.REDWOOD_SAPLING.get());
    }

    static boolean canRootInto(BlockState s) {
        return canGrowInto(s) || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.PODZOL) || s.is(Blocks.COARSE_DIRT)
                || s.is(Blocks.SNOW) || s.is(Blocks.WATER);
    }

    private static final class Builder {
        final LevelAccessor level;
        final RandomSource rnd;
        final BlockPos base;
        final int width;
        final int height;
        final double r0;
        final boolean hollow;
        final int minX;
        final int maxX;
        final int minZ;
        final int maxZ;
        final BlockState log;
        final BlockState wood;
        final BlockState leaves;
        // Hollow layout, worked out before the trunk so the trunk leaves the space empty.
        final double innerR;
        final int hollowTop;
        final Direction door;

        Builder(LevelAccessor level, RandomSource rnd, BlockPos base, int width, int height, boolean hollow, boolean worldgen) {
            this.level = level;
            this.rnd = rnd;
            this.base = base;
            this.width = width;
            this.height = height;
            this.r0 = width / 2.0;
            this.hollow = hollow && width >= 7;
            if (worldgen && level instanceof WorldGenLevel) {
                // World generation may write within one chunk around the chunk the feature started in.
                ChunkPos c = new ChunkPos(base);
                minX = c.getMinBlockX() - 16;
                maxX = c.getMaxBlockX() + 16;
                minZ = c.getMinBlockZ() - 16;
                maxZ = c.getMaxBlockZ() + 16;
            } else {
                minX = base.getX() - REACH;
                maxX = base.getX() + REACH;
                minZ = base.getZ() - REACH;
                maxZ = base.getZ() + REACH;
            }
            this.log = WildBlocks.REDWOOD_LOG.get().defaultBlockState();
            this.wood = WildBlocks.REDWOOD_WOOD.get().defaultBlockState();
            this.leaves = WildBlocks.REDWOOD_LEAVES.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
            this.innerR = r0 - 1.5;
            this.hollowTop = (int) (height * 0.42);
            this.door = Direction.Plane.HORIZONTAL.getRandomDirection(rnd);
        }

        void build() {
            trunk();
            if (width >= 3) {
                roots();
            }
            branches();
            crown();
            if (hollow) {
                hollowInside();
            }
            if (width >= 5) {
                // Great and elder redwoods pay Logging once, when their foot is cut through (Exile Core, #71).
                GiantTrees.grown(level, base, Mth.ceil(radiusAt(0)), width, height);
            }
        }

        double radiusAt(int y) {
            if (width == 1) {
                return 0.5;
            }
            double t = (double) y / height;
            double r = 0.5 + (r0 - 0.5) * (1.0 - 0.5 * Math.pow(t, 1.2));
            if (t > 0.9) {
                r = Math.min(r, 0.5 + (r - 0.5) * (1.0 - t) * 10.0);
            }
            if (y < 4) {
                r += (4 - y) * 0.3; // the flared foot
            }
            return r;
        }

        void trunk() {
            for (int y = -6; y <= height; y++) {
                double r = radiusAt(Math.max(0, y));
                int ri = Mth.ceil(r);
                for (int dx = -ri; dx <= ri; dx++) {
                    for (int dz = -ri; dz <= ri; dz++) {
                        if (dx * dx + dz * dz > r * r) {
                            continue;
                        }
                        BlockPos p = base.offset(dx, y, dz);
                        if (y < 0) {
                            // Fill down to the ground under the foot, so the tree never floats on a slope.
                            if (canGrowInto(level.getBlockState(p))) {
                                set(p, wood, true);
                            }
                            continue;
                        }
                        if (hollow && inHollow(dx, y, dz)) {
                            continue;
                        }
                        set(p, log, false);
                    }
                }
            }
        }

        boolean inHollow(int dx, int y, int dz) {
            return y >= 1 && y <= hollowTop && dx * dx + dz * dz <= innerR * innerR;
        }

        void roots() {
            int n = 4 + rnd.nextInt(width);
            double start = rnd.nextDouble() * Math.PI * 2;
            for (int i = 0; i < n; i++) {
                double a = start + i * Math.PI * 2 / n + (rnd.nextDouble() - 0.5) * 0.5;
                // Keep the doorway between two roots clear.
                if (hollow && Math.abs(Mth.wrapDegrees(Math.toDegrees(a) - door.toYRot() - 90)) < 25) {
                    continue;
                }
                int length = Math.min(REACH - 2, width * 2 + 2 + rnd.nextInt(4));
                double y = 1 + rnd.nextInt(2) + width / 2.0;
                double cos = Math.cos(a);
                double sin = Math.sin(a);
                int thick = width >= 5 ? 1 : 0;
                for (int s = 0; s <= length + 4; s++) {
                    double d = r0 + s * 0.9;
                    if (d > REACH - 1) {
                        break;
                    }
                    int x = (int) Math.round(cos * d);
                    int z = (int) Math.round(sin * d);
                    for (int tx = -thick; tx <= thick; tx++) {
                        for (int tz = -thick; tz <= thick; tz++) {
                            if (thick > 0 && s > length / 2 && (tx != 0 || tz != 0)) {
                                continue;
                            }
                            set(base.offset(x + tx, (int) Math.round(y), z + tz), wood, true);
                        }
                    }
                    // Above ground the root slopes down; past its length it dives into the earth.
                    y -= s < length ? 0.55 : 1.0;
                }
            }
        }

        void branches() {
            if (height < 26) {
                return;
            }
            int y = (int) (height * 0.5);
            while (y < height * 0.9) {
                int count = 1 + rnd.nextInt(width >= 5 ? 3 : 2);
                for (int k = 0; k < count; k++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    double r = radiusAt(y);
                    int length = 2 + rnd.nextInt(Math.max(1, (int) r0 + 3));
                    double cos = Math.cos(a);
                    double sin = Math.sin(a);
                    BlockState branch = log.setValue(RotatedPillarBlock.AXIS, Math.abs(cos) > Math.abs(sin) ? Direction.Axis.X : Direction.Axis.Z);
                    BlockPos end = base;
                    for (int s = 0; s <= length; s++) {
                        double d = r + s;
                        end = base.offset((int) Math.round(cos * d), y + s / 2, (int) Math.round(sin * d));
                        set(end, branch, false);
                    }
                    blob(end, 2 + rnd.nextInt(2));
                }
                y += 3 + rnd.nextInt(4);
            }
        }

        void blob(BlockPos c, int r) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        double e = (dx * dx + dz * dz) / (double) (r * r) + dy * dy / 2.0;
                        if (e <= 1.0 && !(e > 0.7 && rnd.nextFloat() < 0.3)) {
                            setLeaves(c.offset(dx, dy, dz));
                        }
                    }
                }
            }
        }

        void crown() {
            int from = width == 1 ? (int) (height * 0.4) : (int) (height * 0.8);
            int to = height + 2;
            double maxR = width == 1 ? 3.0 : r0 + 2.5;
            for (int y = from; y <= to; y++) {
                double t = (double) (y - from) / (to - from);
                double r = maxR * (1.0 - t) + 1.0;
                // A ragged cone: every third layer pulled in, edges thinned.
                if ((y - from) % 3 == 2) {
                    r *= 0.7;
                }
                int ri = Mth.ceil(r);
                for (int dx = -ri; dx <= ri; dx++) {
                    for (int dz = -ri; dz <= ri; dz++) {
                        double d2 = dx * dx + dz * dz;
                        if (d2 <= r * r && !(d2 > (r - 1) * (r - 1) && rnd.nextFloat() < 0.35)) {
                            setLeaves(base.offset(dx, y, dz));
                        }
                    }
                }
            }
            set(base.above(height + 1), log, false);
        }

        void hollowInside() {
            BlockState planks = WildBlocks.REDWOOD_PLANKS.get().defaultBlockState();
            // Floor and doorway.
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz <= innerR * innerR) {
                        set(base.offset(dx, 0, dz), planks, false);
                    }
                }
            }
            Direction side = door.getClockWise();
            for (int s = 1; s <= REACH; s++) {
                BlockPos p = base.relative(door, s);
                if (s > r0 + 1.5) {
                    break;
                }
                for (int w = 0; w <= 1; w++) {
                    for (int y = 1; y <= 3; y++) {
                        set(p.relative(side, w).above(y), Blocks.AIR.defaultBlockState(), false);
                    }
                }
            }
            // Spiral stair: one step per block of height, walking around the inside wall.
            List<int[]> ring = new ArrayList<>();
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double d2 = dx * dx + dz * dz;
                    if (d2 <= innerR * innerR && d2 > (innerR - 1.2) * (innerR - 1.2)) {
                        ring.add(new int[] {dx, dz});
                    }
                }
            }
            ring.sort(Comparator.comparingDouble(c -> Math.atan2(c[1], c[0])));
            int chamberFloor = hollowTop - 4;
            int start = rnd.nextInt(ring.size());
            for (int y = 1; y < chamberFloor; y++) {
                int[] c = ring.get((start + y) % ring.size());
                set(base.offset(c[0], y, c[1]), planks, false);
            }
            // Chamber floor, with the stair's last two steps left open.
            int[] last = ring.get((start + chamberFloor) % ring.size());
            int[] prev = ring.get((start + chamberFloor - 1) % ring.size());
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    boolean hole = (dx == last[0] && dz == last[1]) || (dx == prev[0] && dz == prev[1]);
                    if (dx * dx + dz * dz <= innerR * innerR && !hole) {
                        set(base.offset(dx, chamberFloor, dz), planks, false);
                    }
                }
            }
            set(base.offset(last[0], chamberFloor, last[1]), planks, false);
            // Knot-hole windows and a lantern; a barrel against the wall.
            for (Direction d : new Direction[] {door.getOpposite(), side}) {
                set(base.relative(d, (int) Math.ceil(r0)).above(chamberFloor + 2), Blocks.AIR.defaultBlockState(), false);
                set(base.relative(d, (int) Math.ceil(r0) - 1).above(chamberFloor + 2), Blocks.AIR.defaultBlockState(), false);
            }
            set(base.above(chamberFloor + 1), Blocks.LANTERN.defaultBlockState(), false);
            BlockPos barrel = base.relative(door.getOpposite(), 1).relative(side.getOpposite(), 1).above(chamberFloor + 1);
            set(barrel, com.cybersicilian.exile_core.world.rewrite.LootHolds.forLoot(Blocks.BARREL.defaultBlockState()), false);
            RandomizableContainer.setBlockEntityLootTable(level, rnd, barrel, CHAMBER_LOOT);
            // Heartwood: the dense core above the chamber.
            for (int y = hollowTop + 1; y < height * 0.75; y++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        set(base.offset(dx, y, dz), WildBlocks.REDWOOD_HEARTWOOD.get().defaultBlockState(), false);
                    }
                }
            }
            cellar(side);
        }

        void cellar(Direction side) {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    for (int y = -6; y <= -1; y++) {
                        boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3 || y == -6 || y == -1;
                        set(base.offset(dx, y, dz), wall ? wood : air, true);
                    }
                }
            }
            // A ladder from the hollow's floor down the cellar's wall.
            Direction facing = side;
            BlockPos ladder = base.relative(side.getOpposite(), 2);
            for (int y = 0; y >= -5; y--) {
                set(ladder.above(y), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing), true);
            }
            BlockPos lantern = base.relative(side, 2).below(5);
            set(lantern, Blocks.LANTERN.defaultBlockState(), true);
            BlockPos barrel = base.relative(door, 2).below(5);
            set(barrel, com.cybersicilian.exile_core.world.rewrite.LootHolds.forLoot(Blocks.BARREL.defaultBlockState()), true);
            RandomizableContainer.setBlockEntityLootTable(level, rnd, barrel, CELLAR_LOOT);
        }

        void setLeaves(BlockPos p) {
            if (inBounds(p) && level.getBlockState(p).isAir()) {
                level.setBlock(p, leaves, 2);
            }
        }

        void set(BlockPos p, BlockState s, boolean ground) {
            if (!inBounds(p)) {
                return;
            }
            BlockState here = level.getBlockState(p);
            boolean ok = ground ? canRootInto(here) : (canGrowInto(here) || here.is(WildBlocks.REDWOOD_LOG.get()) || s.isAir()
                    || here.is(WildBlocks.REDWOOD_WOOD.get()) || here.is(WildBlocks.REDWOOD_PLANKS.get()));
            if (ok || s.isAir()) {
                level.setBlock(p, s, 2);
            }
        }

        boolean inBounds(BlockPos p) {
            return p.getX() >= minX && p.getX() <= maxX && p.getZ() >= minZ && p.getZ() <= maxZ
                    && p.getY() > level.getMinBuildHeight() && p.getY() < level.getMaxBuildHeight();
        }
    }
}
