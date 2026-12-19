package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * What the winged Aviari left on the Welkin's wild islands (docs/welkin.md, "What stands on the islands"; Ian,
 * 2026-12-18: "more aviari themed structures as well in the welkin"). They build in windspar, the sky's own timber,
 * and for wings: nothing here has a door at the ground, a stair or a ladder, so whoever comes on foot brings blocks
 * to climb by. Each holds the island's chest and has one verb. Local frame: y 0 is the floor (the pad's top), the
 * front faces south (+z).
 */
final class AviariBuildings {
    private AviariBuildings() {
    }

    static BlockState planks() {
        return Placer.modBlock("exile_wilderness:windspar_planks", Blocks.SPRUCE_PLANKS);
    }

    static BlockState post() {
        return Placer.modBlock("exile_wilderness:stripped_windspar_log", Blocks.STRIPPED_SPRUCE_LOG);
    }

    /** A pole: a fence joined to nothing. */
    static BlockState pole() {
        return Placer.modBlock("exile_wilderness:windspar_fence", Blocks.SPRUCE_FENCE);
    }

    static BlockState slab(boolean top) {
        BlockState s = Placer.modBlock("exile_wilderness:windspar_slab", Blocks.SPRUCE_SLAB);
        return s.hasProperty(SlabBlock.TYPE) ? s.setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM) : s;
    }

    static BlockState beam(Placer pl, Direction.Axis local) {
        Direction.Axis axis = local == Direction.Axis.Y ? local : pl.turn(local == Direction.Axis.X ? Direction.EAST : Direction.SOUTH).getAxis();
        BlockState s = post();
        return s.hasProperty(RotatedPillarBlock.AXIS) ? s.setValue(RotatedPillarBlock.AXIS, axis) : s;
    }

    static BlockState lantern(boolean hanging) {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging);
    }

    /** A nest: hay, now and then with a turtle egg's worth of pale wool in it. */
    static BlockState nest(RandomSource rnd) {
        return rnd.nextInt(4) == 0 ? Blocks.WHITE_WOOL.defaultBlockState()
                : Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }

    /**
     * A loft: a round windspar tower with no way in at the ground. Four flight-holes open two-thirds of the way up,
     * each with a perch beam run out under it; inside at that height is a floor of nests and the chest; a peaked
     * cap with a lantern under it. Verb: reach.
     */
    /** The loft's nest floor, from the pad's top; its household stands on it ({@code SkyIslandPiece#household}). */
    static final int LOFT_FLOOR = 9;

    static void loft(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 4, 4, IslandBuilding.AVIARI_LOFT.height);
        int floor = LOFT_FLOOR, eaves = 13;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = Math.hypot(x, z);
                if (d > 3.6) continue;
                boolean wall = d > 2.5;
                pl.set(x, 0, z, wall ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                boolean hole = (x == 0 || z == 0) && wall;   // the four flight-holes, two high
                for (int y = 1; y <= eaves; y++) {
                    if (wall && !(hole && (y == floor + 1 || y == floor + 2))) {
                        pl.set(x, y, z, y == 1 ? Aerie.brick(rnd, 0.3f) : Math.abs(x) == Math.abs(z) || y % 4 == 0 ? post() : planks());
                    }
                }
                if (!wall) {
                    pl.set(x, floor, z, planks());
                    if (d > 1.5 && rnd.nextInt(3) != 0) pl.set(x, floor + 1, z, nest(rnd));   // the ring round the chest stays clear to stand on
                }
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {   // a perch under each hole
            for (int out = 4; out <= 5; out++) {
                pl.set(side.getStepX() * out, floor, side.getStepZ() * out, beam(pl, side.getAxis()));
            }
        }
        for (int ring = 0; ring <= 3; ring++) {   // the cap, a ring narrower each course
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    double d = Math.hypot(x, z);
                    if (d <= 4.3 - ring * 1.3 && (ring == 3 || d > 3.0 - ring * 1.3)) pl.set(x, eaves + 1 + ring, z, ring == 3 ? post() : planks());
                }
            }
        }
        pl.set(0, eaves, 0, lantern(true));
        pl.set(0, eaves + 1, 0, planks());
        pl.loot(0, floor + 1, 0, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), site.loot(), rnd);
    }

    /**
     * A wind shrine: six windspar poles of unlike heights in a ring, a crossbeam from each toward the middle with a
     * bell, a chain of amethyst or a lantern hung from it, round a calcite dais where the offerings barrel stands.
     * Verb: ring.
     */
    static void windShrine(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 5, 5, IslandBuilding.WIND_SHRINE.height);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) + Math.abs(z) <= 3) pl.set(x, 0, z, Blocks.CALCITE.defaultBlockState());
                if (Math.abs(x) + Math.abs(z) <= 1) pl.set(x, 1, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
            }
        }
        pl.loot(0, 1, 0, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), site.loot(), rnd);
        int[][] at = {{4, 0}, {2, 4}, {-2, 4}, {-4, 0}, {-2, -4}, {2, -4}};
        for (int k = 0; k < at.length; k++) {
            int x = at[k][0], z = at[k][1], tall = 5 + rnd.nextInt(5);
            pl.set(x, 0, z, Blocks.STONE_BRICKS.defaultBlockState());
            pl.set(x, 1, z, post());
            for (int y = 2; y <= tall; y++) pl.set(x, y, z, pole());
            // the crossbeam, one block toward the middle, and what hangs from it
            int bx = x - Integer.signum(x), bz = z == 0 ? 0 : z - Integer.signum(z);
            pl.set(x, tall + 1, z, planks());
            pl.set(bx, tall + 1, bz, planks());
            switch (k % 3) {
                case 0 -> pl.set(bx, tall, bz, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
                case 1 -> {
                    pl.set(bx, tall, bz, Blocks.CHAIN.defaultBlockState());
                    pl.set(bx, tall - 1, bz, Blocks.CHAIN.defaultBlockState());
                    pl.set(bx, tall - 2, bz, Blocks.AMETHYST_BLOCK.defaultBlockState());   // it chimes when struck
                }
                default -> {
                    pl.set(bx, tall, bz, Blocks.CHAIN.defaultBlockState());
                    pl.set(bx, tall - 1, bz, lantern(true));
                }
            }
        }
    }

    /**
     * A fledging ledge: a deck on four tall posts with a long plank run out over nothing, where the young first
     * leap; a windsock on a pole, hay heaped below for those who drop. The chest is on the deck. Verb: leap.
     */
    static void fledgingLedge(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 6, 6, IslandBuilding.FLEDGING_LEDGE.height);
        int deck = 9;
        for (int x = -2; x <= 2; x++) {
            for (int z = -4; z <= 0; z++) {
                boolean corner = Math.abs(x) == 2 && (z == -4 || z == 0);
                if (corner) {
                    pl.set(x, 0, z, Blocks.STONE_BRICKS.defaultBlockState());
                    for (int y = 1; y < deck; y++) pl.set(x, y, z, y % 4 == 0 ? planks() : post());
                }
                pl.set(x, deck, z, planks());
            }
        }
        for (int z = 1; z <= 6; z++) pl.set(0, deck, z, z == 6 ? slab(true) : planks());   // the plank
        for (int x = -3; x <= 3; x++) {   // hay under the plank's end
            for (int z = 3; z <= 6; z++) {
                if (Math.abs(x) + Math.abs(z - 5) <= 3 + rnd.nextInt(2)) {
                    pl.set(x, 0, z, Blocks.COARSE_DIRT.defaultBlockState());
                    pl.set(x, 1, z, nest(rnd));
                }
            }
        }
        for (int y = deck + 1; y <= deck + 3; y++) pl.set(-2, y, -4, pole());   // the windsock
        pl.set(-1, deck + 3, -4, Blocks.ORANGE_WOOL.defaultBlockState());
        pl.set(0, deck + 3, -4, Blocks.WHITE_WOOL.defaultBlockState());
        pl.set(2, deck + 1, -4, lantern(false));
        pl.loot(2, deck + 1, -2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, pl.turn(Direction.WEST)), site.loot(), rnd);
    }

    /**
     * Sky biers: the Aviari give their dead to the sky. Three slab platforms on single poles of unlike heights, bones
     * and a skull on each, white wool for a shroud; candles' place is taken by a lantern at each foot. The grave
     * goods (the chest) lie on the tallest. Verb: pay respects, or rob.
     */
    static void skyBier(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 5, 5, IslandBuilding.SKY_BIER.height);
        int[][] at = {{0, -2, 9}, {-3, 2, 6}, {3, 2, 7}};
        for (int k = 0; k < at.length; k++) {
            int cx = at[k][0], cz = at[k][1], tall = at[k][2] + (k == 0 ? 0 : rnd.nextInt(2));
            pl.set(cx, 0, cz, Blocks.STONE_BRICKS.defaultBlockState());
            pl.set(cx, 1, cz, post());
            for (int y = 2; y < tall; y++) pl.set(cx, y, cz, pole());
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) pl.set(cx + x, tall, cz + z, x == 0 && z == 0 ? planks() : slab(true));
            }
            pl.set(cx, tall + 1, cz - 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
            pl.set(cx, tall + 1, cz + 1, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, pl.turn(Direction.SOUTH).getAxis()));
            pl.set(cx + (rnd.nextBoolean() ? 1 : -1), tall + 1, cz, Blocks.WHITE_CARPET.defaultBlockState());
            if (k == 0) {
                pl.loot(cx, tall + 1, cz, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), site.loot(), rnd);
            } else {
                pl.set(cx, tall + 1, cz, Blocks.WHITE_WOOL.defaultBlockState());
            }
            pl.set(cx + 1, 0, cz + 1, Blocks.STONE_BRICKS.defaultBlockState());
            pl.set(cx + 1, 1, cz + 1, lantern(false));
        }
    }
}
