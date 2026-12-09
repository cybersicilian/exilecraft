package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A skrythe's roost (docs/sky-life.md, "Skrythe roosts"): Monster Expansion's wyvern, the First King of the Skies,
 * nests on the biggest major islands. A ring of torn-up logs and mangrove roots, a lining of hay over coarse dirt,
 * bones and the skulls of what it brought home, and its owner at home. The island's sky chest is a barrel sunk under
 * the lining: the hoard. Verb: raid. The wyvern spawns only when Monster Expansion is loaded; without it the roost
 * stands empty.
 */
final class WyvernRoost {
    private static final ResourceLocation SKRYTHE = ResourceLocation.parse("monsterexpansion:skrythe");
    /** The nest's outer radius in blocks; the ring is a block or two thick inside it. */
    private static final int R = 6;

    private WyvernRoost() {
    }

    static void build(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        SkyBuildings.clear(pl, R, R, IslandBuilding.WYVERN_ROOST.height);
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.sqrt(x * x + z * z) + rnd.nextDouble() * 0.6;
                if (d > R + 0.4) {
                    continue;
                }
                if (d > R - 1.6) {
                    // The ring: heaped two or three high, logs lying every which way among roots.
                    int h = 2 + (rnd.nextInt(3) == 0 ? 1 : 0);
                    for (int y = 1; y <= h; y++) {
                        pl.set(x, y, z, rnd.nextInt(3) == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState()
                                : log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.values()[rnd.nextInt(3)]));
                    }
                } else {
                    pl.set(x, 0, z, Blocks.COARSE_DIRT.defaultBlockState());
                    BlockState lining = rnd.nextInt(5) == 0 ? Blocks.BONE_BLOCK.defaultBlockState()
                            : Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
                    if (rnd.nextInt(4) != 0) {
                        pl.set(x, 1, z, lining);
                    }
                }
            }
        }
        // What it brought home: a few skulls on the lining.
        for (int i = 0; i < 3; i++) {
            int x = rnd.nextInt(7) - 3;
            int z = rnd.nextInt(7) - 3;
            pl.set(x, 2, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
        }
        // The hoard, sunk under the lining at the middle.
        pl.set(0, 1, 0, Blocks.HAY_BLOCK.defaultBlockState());
        pl.loot(0, 0, 0, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), site.loot(), rnd);
        pl.spawn(SKRYTHE, 0, 2, 2, RandomSource.create(rnd.nextLong()));
    }
}
