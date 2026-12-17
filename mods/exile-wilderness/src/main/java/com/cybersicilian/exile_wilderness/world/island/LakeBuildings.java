package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.PeriodGlass;
import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * What stands in a sky lake (docs/welkin.md, "What stands on the islands"): a boathouse on stilts with its jetty to
 * the shore, or a glass dome sunk on the bed. Each holds the island's chest.
 */
final class LakeBuildings {
    /** The fisher's tackle: Tide's bait, line and hooks, string, a little food. */
    static final ResourceKey<LootTable> TACKLE = ResourceKey.create(Registries.LOOT_TABLE,
            ExileWilderness.id("chests/sky_boathouse"));
    private static final int JETTY = 16;

    private LakeBuildings() {
    }

    /**
     * A boathouse on spruce stilts over the water near the shore: a slip open to the lake, a landing at the shore
     * end with the fisher's tackle and the chest, a gable roof, and a plank jetty from its door to the bank, with a
     * lantern at the end. Local frame: y 0 is the water's surface, the shore is south (+z), the lake north.
     * Verb: fish.
     */
    static void boathouse(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        for (int x = -3; x <= 3; x++) {
            for (int z = -5; z <= 1; z++) {
                for (int y = 1; y <= IslandBuilding.BOATHOUSE.height; y++) {
                    pl.set(x, y, z, Placer.air());
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -4; z <= 0; z++) {
                boolean side = Math.abs(x) == 2;
                boolean post = side && (z == -4 || z == -2 || z == 0);
                if (post) {
                    for (int y = -site.water(x, z) + 1; y <= 4; y++) {
                        pl.set(x, y, z, log);
                    }
                    continue;
                }
                if (side || z == -1) {
                    pl.set(x, 1, z, planks);
                }
                if (side || z == 0) {
                    boolean door = z == 0 && x == 0;
                    for (int y = 2; y <= 4; y++) {
                        boolean window = side && y == 3 && z == -3;
                        pl.set(x, y, z, door && y <= 3 || window ? Placer.air() : planks);
                    }
                    pl.set(x, 1, z, planks);
                }
                if (z == -4 && !side) {
                    pl.set(x, 4, z, planks); // the beam over the water gate
                }
            }
        }
        // The roof, ridge along the slip, eaves past the walls; the gable ends filled.
        for (int x = -3; x <= 3; x++) {
            int y = Math.abs(x) == 3 ? 4 : 7 - Math.abs(x);
            for (int z = -5; z <= 1; z++) {
                pl.set(x, y, z, x == 0 ? Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                        : Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
                                pl.turn(x < 0 ? Direction.EAST : Direction.WEST)));
            }
            for (int yy = 5; yy < y && Math.abs(x) <= 1; yy++) {
                pl.set(x, yy, -4, planks);
                pl.set(x, yy, 0, planks);
            }
        }
        // The jetty: planks from the door over the water to the bank, posts down to the bed every third plank.
        int z = 1;
        while (z < JETTY && site.inside(0, z) && site.water(0, z) > 0) {
            for (int x = -1; x <= 1; x++) {
                pl.set(x, 1, z, x == 0 ? planks : Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                if (Math.abs(x) == 1 && z % 3 == 0) {
                    for (int y = -site.water(x, z) + 1; y <= 2; y++) {
                        pl.set(x, y, z, y == 2 ? Blocks.SPRUCE_FENCE.defaultBlockState() : log);
                    }
                }
            }
            z++;
        }
        if (site.inside(1, z)) {
            pl.set(1, site.top(1, z) + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
            pl.set(1, site.top(1, z) + 2, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
        pl.loot(-1, 2, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), TACKLE, rnd);
        pl.loot(1, 2, -1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.NORTH)), site.loot(), rnd);
    }

    /**
     * A glass dome on the lake's bed, ribbed with copper, dry inside: a brick floor round a sea lantern, a closed
     * copper hatch at its crown, and the chest. Local frame: y 0 is the first block over the bed at the lake's middle.
     * Verb: dive.
     */
    static void dome(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 0; y <= 3; y++) {
                    double d = Math.sqrt(x * x + y * y + z * z);
                    if (d >= 3.5) {
                        continue;
                    }
                    BlockState s;
                    if (d >= 2.5) {
                        s = x == 0 || z == 0 ? Blocks.WEATHERED_CUT_COPPER.defaultBlockState() : PeriodGlass.CRYSTAL_GLASS.get().defaultBlockState();
                    } else if (y == 0) {
                        s = x == 0 && z == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : Aerie.brick(rnd, 0.3f);
                    } else {
                        s = Placer.air();
                    }
                    pl.set(x, y, z, s);
                }
            }
        }
        pl.set(0, 3, 0, Blocks.WEATHERED_COPPER_TRAPDOOR.defaultBlockState());
        pl.set(-1, 1, 1, Blocks.WEATHERED_COPPER_GRATE.defaultBlockState());
        pl.loot(0, 1, -1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)), site.loot(), rnd);
    }
}
