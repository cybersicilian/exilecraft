package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The padded buildings of the Welkin's islands besides the aerie (the mews, the glasshouse, the Aether gate) and the
 * minor islands' scaffold (docs/welkin.md, "What stands on the islands"). Local frame: y 0 is the floor (the pad's
 * top), the front faces south (+z).
 */
final class SkyBuildings {
    /** The glasshouse's seed store: seeds, saplings and bulbs of the pack's plants. */
    static final ResourceKey<LootTable> SEED_STORE = ResourceKey.create(Registries.LOOT_TABLE,
            ExileWilderness.id("chests/sky_glasshouse"));
    private static final ResourceLocation PEGASUS = ResourceLocation.parse("mobs_of_mythology:pegasus");
    private static final Block[] FLOWERS = {Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER,
            Blocks.LILY_OF_THE_VALLEY, Blocks.BLUE_ORCHID, Blocks.PINK_TULIP, Blocks.FERN, Blocks.FERN};

    private SkyBuildings() {
    }

    /**
     * The order's mews for sky horses: two stalls under a spruce gable, stone below and planks above, a hay bale and
     * a trough in each, gates on the front, a pegasus in one stall and often both. The chest stands in the tack
     * corner. Verb: tame.
     */
    static void mews(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        clear(pl, 5, 5, IslandBuilding.PEGASUS_MEWS.height);
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        for (int x = -4; x <= 4; x++) {
            for (int z = -3; z <= 3; z++) {
                boolean wall = Math.abs(x) == 4 || z == -3;
                pl.set(x, 0, z, wall ? Blocks.STONE_BRICKS.defaultBlockState()
                        : rnd.nextInt(3) == 0 ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                if (wall) {
                    boolean corner = Math.abs(x) == 4 && Math.abs(z) == 3 || x == 0;
                    for (int y = 1; y <= 4; y++) {
                        BlockState s = corner ? post : y == 1 ? Aerie.brick(rnd, 0.4f)
                                : y == 3 && z == -3 && Math.abs(x) == 2 ? Blocks.WEATHERED_COPPER_GRATE.defaultBlockState() : planks;
                        pl.set(x, y, z, s);
                    }
                } else if (z == 3) {
                    // the front: posts at the ends and between the stalls, rails, a gate to each stall
                    for (int y = 1; y <= 4; y++) {
                        if (x == 0 || y == 4) {
                            pl.set(x, y, z, y == 4 ? planks : post);
                        }
                    }
                    BlockState rail = Math.abs(x) == 2
                            ? Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, pl.turn(Direction.SOUTH))
                            : x != 0 ? fence(pl, Blocks.SPRUCE_FENCE, Direction.EAST, Direction.WEST) : null;
                    if (rail != null) {
                        pl.set(x, 1, z, rail);
                    }
                } else if (x == 0) {
                    for (int y = 1; y <= 2; y++) {
                        pl.set(x, y, z, fence(pl, Blocks.SPRUCE_FENCE, Direction.NORTH, Direction.SOUTH));
                    }
                }
            }
        }
        // The gable, ridge along x, stairs facing up the slope, the ends filled with planks under it.
        for (int z = -4; z <= 4; z++) {
            int y = 8 - Math.abs(z);
            for (int x = -5; x <= 5; x++) {
                pl.set(x, y, z, z == 0 ? Blocks.SPRUCE_SLAB.defaultBlockState()
                        : Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
                                pl.turn(z < 0 ? Direction.SOUTH : Direction.NORTH)));
            }
            for (int yy = 5; yy < y && Math.abs(z) <= 3; yy++) {
                pl.set(-4, yy, z, planks);
                pl.set(4, yy, z, planks);
            }
        }
        pl.set(0, 9, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
        for (int side = -1; side <= 1; side += 2) {
            pl.set(side * 3, 1, -2, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    rnd.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z));
            pl.set(side * 2, 1, -2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            pl.set(side, 1, -2, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        }
        RandomSource herd = RandomSource.create(rnd.nextLong());
        pl.spawn(PEGASUS, -2, 1, 0, herd);
        if (herd.nextFloat() < 0.6f) {
            pl.spawn(PEGASUS, 2, 1, 0, herd);
        }
        pl.loot(-3, 1, 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.EAST)), site.loot(), rnd);
    }

    /**
     * The order's glasshouse: a copper frame glazed with glass on a low brick wall, its roof stepped to a copper
     * ridge, a few panes gone; inside, two long beds gone wild with flowers, ferns, azalea and berries either side of
     * a brick path, a full cauldron and the seed store. Verb: gather.
     */
    static void glasshouse(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        clear(pl, 4, 5, IslandBuilding.GLASSHOUSE.height);
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState frame = Blocks.WEATHERED_CUT_COPPER.defaultBlockState();
        for (int x = -3; x <= 3; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean side = Math.abs(x) == 3;
                boolean end = Math.abs(z) == 4;
                boolean door = x == 0 && z == 4;
                if (!side && !end) {
                    boolean bed = Math.abs(x) >= 1;
                    pl.set(x, 0, z, bed ? (rnd.nextBoolean() ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT).defaultBlockState()
                            : Aerie.brick(rnd, 0.3f));
                    if (bed) {
                        pl.set(x, 1, z, plant(rnd));
                    }
                    continue;
                }
                pl.set(x, 0, z, Aerie.brick(rnd, 0.3f));
                boolean post = side && end || side && z % 2 == 0 || end && x == 0 && !door;
                for (int y = 1; y <= 5; y++) {
                    if (door && y <= 2) {
                        pl.set(x, y, z, Placer.air());
                        continue;
                    }
                    BlockState s = y == 1 ? Aerie.brick(rnd, 0.4f) : post || door ? frame
                            : rnd.nextFloat() < 0.12f ? Placer.air() : glass;
                    pl.set(x, y, z, s);
                }
            }
        }
        // The roof: glazed rows stepping in to the ridge, copper ribs over every other row, glass in the gable ends.
        for (int z = -4; z <= 4; z++) {
            boolean rib = z % 2 == 0;
            for (int x = -2; x <= 2; x++) {
                int y = 8 - Math.abs(x);
                pl.set(x, y, z, x == 0 || rib ? frame : rnd.nextFloat() < 0.1f ? Placer.air() : glass);
            }
            if (Math.abs(z) == 4) {
                for (int x = -1; x <= 1; x++) {
                    for (int y = 6; y < 8 - Math.abs(x); y++) {
                        pl.set(x, y, z, glass);
                    }
                }
            }
        }
        pl.set(0, 7, 0, Blocks.WEATHERED_COPPER_GRATE.defaultBlockState());
        pl.set(2, 1, -3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        pl.loot(-2, 1, -3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), SEED_STORE, rnd);
        pl.loot(0, 1, -3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)), site.loot(), rnd);
    }

    private static BlockState plant(RandomSource rnd) {
        int r = rnd.nextInt(12);
        if (r == 0) {
            return Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 1 + rnd.nextInt(3));
        }
        if (r == 1) {
            return (rnd.nextBoolean() ? Blocks.AZALEA : Blocks.FLOWERING_AZALEA).defaultBlockState();
        }
        if (r == 2) {
            return Blocks.MOSS_CARPET.defaultBlockState();
        }
        return r < 5 ? Placer.air() : FLOWERS[rnd.nextInt(FLOWERS.length)].defaultBlockState();
    }

    /**
     * A glowstone portal frame on a pale dais (the Aether's holystone where it is installed), stood the old way, two
     * to three of its blocks fallen out; a calcite stone either side crowned with amethyst, a full cauldron to fill a
     * bucket from, and the sky chest behind. The Welkin is the one place an Aether portal lights. Verb: mend.
     */
    static void aetherGate(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        clear(pl, 4, 4, IslandBuilding.AETHER_GATE.height);
        BlockState holystone = Placer.modBlock("aether:holystone_bricks", Blocks.POLISHED_DIORITE);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                if (x * x + z * z <= 13) {
                    pl.set(x, 0, z, x * x + z * z <= 2 ? Blocks.CALCITE.defaultBlockState()
                            : rnd.nextInt(4) == 0 ? Blocks.POLISHED_DIORITE.defaultBlockState() : holystone);
                }
            }
        }
        // The frame, 5 by 6 round a 3 by 4 opening, with two or three of its 14 side blocks fallen out (the mending
        // is the player's; the sky chest holds glowstone).
        List<int[]> sides = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int y = 1; y <= 6; y++) {
                boolean rim = Math.abs(x) == 2 || y == 1 || y == 6;
                boolean corner = Math.abs(x) == 2 && (y == 1 || y == 6);
                if (corner) {
                    pl.set(x, y, 0, Blocks.GLOWSTONE.defaultBlockState());
                } else if (rim) {
                    sides.add(new int[] {x, y});
                }
            }
        }
        for (int gone = 2 + rnd.nextInt(2); gone > 0; gone--) {
            sides.remove(rnd.nextInt(sides.size()));
        }
        for (int[] s : sides) {
            pl.set(s[0], s[1], 0, Blocks.GLOWSTONE.defaultBlockState());
        }
        for (int side = -1; side <= 1; side += 2) {
            pl.set(side * 3, 1, 0, Blocks.CALCITE.defaultBlockState());
            pl.set(side * 3, 2, 0, Blocks.CALCITE.defaultBlockState());
            pl.set(side * 3, 3, 0, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
        }
        pl.set(-2, 1, -2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        pl.loot(1, 1, -2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)), site.loot(), rnd);
    }

    /**
     * A builder's scaffold left standing from the ground up to a minor island's rim, a plank or two across to the
     * grass, and at its head a lantern on a post and the climbers' cache. Verb: climb.
     */
    static void scaffold(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        int in = 1;
        while (in < 4 && !site.inside(0, in)) {
            in++;
        }
        if (!site.inside(0, in)) {
            return;
        }
        int top = site.top(0, in);
        int ground = pl.groundY(0, 0) - pl.world(0, 0, 0).getY();
        BlockState stage = Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0)
                .setValue(ScaffoldingBlock.BOTTOM, false);
        for (int y = ground; y <= top; y++) {
            pl.set(0, y, 0, stage);
        }
        for (int z = 1; z < in; z++) {
            pl.set(0, top, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        if (site.inside(-1, in)) {
            pl.set(-1, site.top(-1, in) + 1, in, Blocks.SPRUCE_FENCE.defaultBlockState());
            pl.set(-1, site.top(-1, in) + 2, in, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
        if (site.inside(1, in)) {
            pl.loot(1, site.top(1, in) + 1, in, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP),
                    site.loot(), rnd);
        }
    }

    /** Air over a building's site, its half-width across and its depth front to back. */
    static void clear(Placer pl, int halfX, int halfZ, int height) {
        for (int x = -halfX; x <= halfX; x++) {
            for (int z = -halfZ; z <= halfZ; z++) {
                for (int y = 1; y <= height; y++) {
                    pl.set(x, y, z, Placer.air());
                }
            }
        }
    }

    /** A fence joined toward the given local sides (worldgen doesn't update shapes). */
    static BlockState fence(Placer pl, Block fence, Direction... localSides) {
        BlockState s = fence.defaultBlockState();
        for (Direction d : localSides) {
            s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(pl.turn(d)), true);
        }
        return s;
    }
}
