package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * An Artificer airship come down on a major island (docs/welkin.md, "What stands on the islands"): a dark oak hull
 * banded with copper, its bow driven into the ground, its deck stove in; the envelope's ribs standing over it, some
 * broken, with the torn canvas caught across them and spread on the grass; a cabin on the after deck holding the sky
 * chest; the propeller at the stern; and the cargo spilled beside it, one crate still whole. Verb: salvage.
 * Local frame: y 0 is the pad's top, the bow points south (+z).
 */
final class AirshipWreck {
    /** The cargo crate: copper, Create's parts and an airship's propeller, string and canvas. */
    static final ResourceKey<LootTable> SALVAGE = ResourceKey.create(Registries.LOOT_TABLE,
            ExileWilderness.id("chests/airship_salvage"));
    private static final int LENGTH = 6;

    private AirshipWreck() {
    }

    static void build(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, 6, 7, IslandBuilding.AIRSHIP_WRECK.height);
        hull(pl, rnd);
        ribs(pl, rnd, site);
        BlockState hub = Placer.modBlock("create:andesite_casing", Blocks.POLISHED_ANDESITE);
        pl.set(0, 2, -LENGTH - 1, hub);
        BlockState blade = Blocks.SPRUCE_FENCE.defaultBlockState();
        pl.set(-1, 2, -LENGTH - 1, blade);
        pl.set(1, 3, -LENGTH - 1, blade);
        pl.set(0, 1, -LENGTH - 1, blade);
        // The cabin on the after deck: plank walls, a slab roof, its door forward; the sky chest inside.
        for (int x = -1; x <= 1; x++) {
            for (int z = -4; z <= -2; z++) {
                boolean wall = Math.abs(x) == 1 || z == -4 || z == -2 && x != 0;
                pl.set(x, 3, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int y = 4; y <= 5; y++) {
                    pl.set(x, y, z, wall ? (y == 5 && x == 0 ? Blocks.WEATHERED_COPPER_GRATE : Blocks.SPRUCE_PLANKS)
                            .defaultBlockState() : Placer.air());
                }
                pl.set(x, 6, z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
        // The cargo, spilled over the side: empty barrels, and one crate still holding its load.
        int[][] spill = {{4, -1}, {5, 1}, {4, 3}, {-4, 2}};
        for (int[] c : spill) {
            if (site.inside(c[0], c[1]) && site.water(c[0], c[1]) == 0) {
                pl.set(c[0], site.top(c[0], c[1]) + 1, c[1], Blocks.BARREL.defaultBlockState()
                        .setValue(BarrelBlock.FACING, Direction.from3DDataValue(rnd.nextInt(6))));
            }
        }
        if (site.inside(-4, -1) && site.water(-4, -1) == 0) {
            pl.loot(-4, site.top(-4, -1) + 1, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP),
                    SALVAGE, rnd);
        }
        pl.loot(0, 4, -3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)), site.loot(), rnd);
    }

    /** Half the hull's width at a station along it: full amidships, narrowing to the posts. */
    private static int width(int z) {
        int a = Math.abs(z);
        return a <= 3 ? 2 : a < LENGTH ? 1 : 0;
    }

    /** The hull: keel, bottom, sides banded with copper, the hold's floor, the deck with holes; the bow sunk in. */
    private static void hull(Placer pl, RandomSource rnd) {
        for (int z = -LENGTH; z <= LENGTH; z++) {
            int w = width(z);
            int sink = Math.max(0, z - 2);
            pl.set(0, -sink, z, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            for (int x = -w; x <= w; x++) {
                if (Math.abs(x) == w) {
                    for (int y = 1; y <= 3; y++) {
                        if (w > 0 && rnd.nextFloat() < 0.12f) {
                            continue; // stove in
                        }
                        BlockState side = z % 4 == 0 ? Blocks.WEATHERED_CUT_COPPER.defaultBlockState()
                                : Blocks.DARK_OAK_PLANKS.defaultBlockState();
                        pl.set(x, y - sink, z, w == 0 ? Blocks.DARK_OAK_LOG.defaultBlockState() : side);
                    }
                    continue;
                }
                pl.set(x, -sink, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                pl.set(x, 1 - sink, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                if (Math.abs(z) <= 3 && rnd.nextFloat() > 0.4f) {
                    pl.set(x, 3 - sink, z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                }
            }
        }
    }

    /**
     * The envelope's ribs: spruce arches over the hull, some broken off; the canvas caught over the after ribs and
     * fallen to the grass on one side.
     */
    private static void ribs(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        int[] stations = {-5, -2, 1, 4};
        for (int z : stations) {
            int sink = Math.max(0, z - 2);
            double end = z > 2 ? Math.PI * (0.35 + rnd.nextDouble() * 0.3) : Math.PI;
            for (double t = 0; t <= end; t += 0.2) {
                int x = (int) Math.round(Math.cos(t) * 4);
                int y = 3 + (int) Math.round(Math.sin(t) * 4) - sink;
                pl.set(x, y, z, Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
        for (int z = -5; z <= 1; z++) {
            for (double t = Math.PI * 0.3; t <= Math.PI * 0.7; t += 0.15) {
                if (rnd.nextFloat() < 0.15f) {
                    continue; // torn
                }
                int x = (int) Math.round(Math.cos(t) * 4);
                int y = 4 + (int) Math.round(Math.sin(t) * 4);
                pl.set(x, y, z, (rnd.nextInt(3) == 0 ? Blocks.LIGHT_GRAY_WOOL : Blocks.WHITE_WOOL).defaultBlockState());
            }
        }
        int side = rnd.nextBoolean() ? 1 : -1;
        for (int x = 3; x <= 6; x++) {
            for (int z = -5; z <= 0; z++) {
                int lx = x * side;
                if (rnd.nextFloat() < 0.75f && site.inside(lx, z) && site.water(lx, z) == 0) {
                    pl.set(lx, site.top(lx, z) + 1, z, (rnd.nextInt(3) == 0 ? Blocks.LIGHT_GRAY_CARPET : Blocks.WHITE_CARPET)
                            .defaultBlockState());
                }
            }
        }
    }
}
