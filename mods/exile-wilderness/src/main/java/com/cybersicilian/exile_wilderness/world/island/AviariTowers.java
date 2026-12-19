package com.cybersicilian.exile_wilderness.world.island;

import static com.cybersicilian.exile_wilderness.world.island.AviariBuildings.beam;
import static com.cybersicilian.exile_wilderness.world.island.AviariBuildings.lantern;
import static com.cybersicilian.exile_wilderness.world.island.AviariBuildings.nest;
import static com.cybersicilian.exile_wilderness.world.island.AviariBuildings.planks;
import static com.cybersicilian.exile_wilderness.world.island.AviariBuildings.pole;
import static com.cybersicilian.exile_wilderness.world.island.AviariBuildings.post;
import static com.cybersicilian.exile_wilderness.world.island.AviariBuildings.slab;

import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Aviari's towers on the Welkin's wild islands (docs/welkin.md, "What stands on the islands"; Ian, 2026-12-18:
 * "more structures, towers, etc."). As {@link AviariBuildings}: windspar, built for wings, no ground door, stair or
 * ladder; each holds the island's chest and has one verb. Local frame: y 0 is the floor, the front faces south (+z).
 */
final class AviariTowers {
    private AviariTowers() {
    }

    private static BlockState barrel() {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
    }

    /** A railless deck of planks, slabs at its edge, {@code r} out from the middle each way. */
    private static void deck(Placer pl, int cx, int y, int cz, int r) {
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (Math.abs(x) == r && Math.abs(z) == r && r > 1) continue;   // corners cut
                pl.set(cx + x, y, cz + z, Math.max(Math.abs(x), Math.abs(z)) == r ? slab(true) : planks());
            }
        }
    }

    /**
     * A watch spire: one mast of logs 22 tall, braced at the foot, a crow's nest two-thirds up and a signal deck on
     * top with a brazier (a campfire on a hay bale, whose smoke stands tall) and the chest. Verb: signal.
     */
    static void watchSpire(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 4, 4, IslandBuilding.WATCH_SPIRE.height);
        int top = 22, nest = 14;
        for (Direction side : Direction.Plane.HORIZONTAL) {   // four braces leaning in
            for (int k = 1; k <= 3; k++) {
                int out = 4 - k;
                pl.set(side.getStepX() * out, 0, side.getStepZ() * out, Blocks.STONE_BRICKS.defaultBlockState());
                pl.set(side.getStepX() * out, k, side.getStepZ() * out, post());
            }
        }
        for (int y = 0; y <= top; y++) pl.set(0, y, 0, y == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : post());
        deck(pl, 0, nest, 0, 2);
        pl.set(0, nest, 0, post());
        pl.set(2, nest + 1, 0, lantern(false));
        deck(pl, 0, top, 0, 3);
        pl.set(0, top + 1, 0, Blocks.HAY_BLOCK.defaultBlockState());
        pl.set(0, top + 2, 0, Blocks.CAMPFIRE.defaultBlockState());
        pl.loot(-2, top + 1, 0, barrel(), site.loot(), rnd);
        for (int y = top + 1; y <= top + 3; y++) pl.set(2, y, 2, pole());   // a pennant
        pl.set(1, top + 3, 2, Blocks.LIGHT_BLUE_WOOL.defaultBlockState());
    }

    /**
     * Twin towers: two square windspar towers of unlike heights, each with a flight-hole near its top, joined high up
     * by a sagging rope bridge with no rail. The chest is in the taller. Verb: cross.
     */
    static void twinTowers(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 8, 3, IslandBuilding.TWIN_TOWERS.height);
        int[] tall = {17, 13};
        int walk = 11;
        for (int t = 0; t < 2; t++) {
            int cx = t == 0 ? -6 : 6, inward = t == 0 ? 1 : -1;
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2, corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                    pl.set(cx + x, 0, z, Blocks.STONE_BRICKS.defaultBlockState());
                    for (int y = 1; y <= tall[t]; y++) {
                        boolean door = x == 2 * inward && z == 0 && (y == walk + 1 || y == walk + 2);   // onto the bridge
                        boolean hole = z == 2 && x == 0 && (y == tall[t] - 2 || y == tall[t] - 1);   // the flight-hole
                        if (wall && !door && !hole) pl.set(cx + x, y, z, corner ? post() : y == 1 ? Aerie.brick(rnd, 0.3f) : planks());
                    }
                    if (!wall) pl.set(cx + x, walk, z, planks());
                    pl.set(cx + x, tall[t] + 1, z, wall ? slab(false) : planks());
                }
            }
            pl.set(cx, tall[t] + 2, 0, lantern(false));
            pl.set(cx, walk + 1, -1, nest(rnd));
        }
        for (int x = -3; x <= 3; x++) {   // the rope bridge: a plank wide, sagging a block at the middle
            pl.set(x, Math.abs(x) <= 1 ? walk - 1 : walk, 0, Math.abs(x) == 2 ? slab(false) : Math.abs(x) <= 1 ? slab(true) : planks());
        }
        pl.loot(-6, walk + 1, 1, barrel(), site.loot(), rnd);
    }

    /**
     * A tiered roost: a mast with five open rings of perches, each ring narrower than the one under it, like a
     * pagoda with no walls or floors; nests on the lowest ring, a lantern under each, the chest on the second.
     * Verb: perch.
     */
    static void tieredRoost(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 6, 6, IslandBuilding.TIERED_ROOST.height);
        int tiers = 5, gap = 4;
        for (int y = 0; y <= tiers * gap + 2; y++) pl.set(0, y, 0, y == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : post());
        for (int t = 0; t < tiers; t++) {
            int y = 3 + t * gap, r = 6 - t;
            for (Direction side : Direction.Plane.HORIZONTAL) {   // four spokes, and the ring's rim between them
                for (int d = 1; d <= r; d++) pl.set(side.getStepX() * d, y, side.getStepZ() * d, beam(pl, side.getAxis()));
                Direction turn = side.getClockWise();
                for (int w = -(r - 1); w <= r - 1; w++) {
                    if (Math.abs(w) > r / 2) continue;   // the rim is open at its corners
                    pl.set(side.getStepX() * r + turn.getStepX() * w, y, side.getStepZ() * r + turn.getStepZ() * w, slab(true));
                }
                pl.set(side.getStepX() * (r - 1), y - 1, side.getStepZ() * (r - 1), lantern(true));
                if (t == 0) pl.set(side.getStepX() * r, y + 1, side.getStepZ() * r, nest(rnd));
            }
        }
        pl.set(0, tiers * gap + 3, 0, pole());
        pl.set(0, tiers * gap + 4, 0, pole());
        pl.loot(2, 3 + gap + 1, 0, barrel(), site.loot(), rnd);
    }

    /**
     * A stilt granary: a round plank bin with a thatch cap on four long legs, well off the ground and the damp, its
     * only opening a hatch in the cap's side; rat-guards (slabs) half way up each leg. Verb: gather.
     */
    static void stiltGranary(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 4, 4, IslandBuilding.STILT_GRANARY.height);
        int floor = 8, eaves = 12;
        for (int x = -2; x <= 2; x += 4) {
            for (int z = -2; z <= 2; z += 4) {
                pl.set(x, 0, z, Blocks.STONE_BRICKS.defaultBlockState());
                for (int y = 1; y < floor; y++) pl.set(x, y, z, post());
                for (Direction side : Direction.Plane.HORIZONTAL) pl.set(x + side.getStepX(), 4, z + side.getStepZ(), slab(true));
            }
        }
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = Math.hypot(x, z);
                if (d > 3.6) continue;
                pl.set(x, floor, z, planks());
                boolean wall = d > 2.5, hatch = x == 0 && z > 0;
                for (int y = floor + 1; y <= eaves; y++) {
                    if (wall && !(hatch && y == eaves)) pl.set(x, y, z, y == floor + 2 ? post() : planks());
                    else if (!wall && y <= floor + 2 && rnd.nextInt(3) != 0) pl.set(x, y, z, Blocks.HAY_BLOCK.defaultBlockState());
                }
            }
        }
        for (int ring = 0; ring <= 2; ring++) {   // the thatch cap
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    double d = Math.hypot(x, z);
                    if (d <= 4.3 - ring * 1.6 && (ring == 2 || d > 2.7 - ring * 1.6)) pl.set(x, eaves + 1 + ring, z, Blocks.HAY_BLOCK.defaultBlockState());
                }
            }
        }
        pl.loot(0, floor + 1, 0, barrel(), site.loot(), rnd);
        pl.set(0, floor + 2, 0, Placer.air());
        pl.set(0, eaves, 0, lantern(true));
    }

    /**
     * A wind wheel: a tapering windspar tower with a four-armed wheel of wool sails on its south face, and an open
     * lantern room on top where the chest stands. It does no work; the Aviari read the wind by it. Verb: read the wind.
     */
    static void windWheel(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 6, 4, IslandBuilding.WIND_WHEEL.height);
        int top = 15, hub = 10;
        for (int y = 0; y <= top; y++) {
            int r = y < 5 ? 2 : 1;   // it tapers once
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    boolean wall = Math.abs(x) == r || Math.abs(z) == r;
                    if (y == 0) pl.set(x, 0, z, Blocks.STONE_BRICKS.defaultBlockState());
                    else if (wall) pl.set(x, y, z, Math.abs(x) == r && Math.abs(z) == r ? post() : y == 1 ? Aerie.brick(rnd, 0.3f) : planks());
                }
            }
        }
        deck(pl, 0, top + 1, 0, 2);   // the lantern room: a deck, four poles, a cap
        for (int x = -2; x <= 2; x += 4) {
            for (int z = -2; z <= 2; z += 4) {
                pl.set(x, top + 1, z, planks());
                pl.set(x, top + 2, z, pole());
                pl.set(x, top + 3, z, pole());
            }
        }
        deck(pl, 0, top + 4, 0, 2);
        pl.set(0, top + 3, 0, lantern(true));
        pl.loot(0, top + 2, -1, barrel(), site.loot(), rnd);
        pl.set(0, hub, 2, beam(pl, Direction.Axis.Z));   // the axle, then the wheel a block proud of the wall
        pl.set(0, hub, 3, post());
        int[][] arms = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] a : arms) {
            for (int d = 1; d <= 5; d++) {
                pl.set(a[0] * d, hub + a[1] * d, 3, pole());
                if (d >= 2) {   // the sail trails one side of its arm
                    BlockState sail = (d + (a[0] != 0 ? 0 : 1)) % 2 == 0 ? Blocks.WHITE_WOOL.defaultBlockState() : Blocks.LIGHT_BLUE_WOOL.defaultBlockState();
                    pl.set(a[0] * d - a[1], hub + a[1] * d + a[0], 3, sail);
                }
            }
        }
    }
}
