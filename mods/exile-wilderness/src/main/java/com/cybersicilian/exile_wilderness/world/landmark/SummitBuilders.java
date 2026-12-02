package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The summits' landmarks (docs/welkin.md, "Summits"), each on the top block of a great peak above the clouds with
 * the peak's own name: a climbers' cairn on most, and the Artificers' storm-watch on a summit broad enough to hold
 * the Gale Orrery. Local frame: y 0 is the first free block over the summit.
 */
final class SummitBuilders {
    private SummitBuilders() {
    }

    /** A writable book in the cairn's barrel: the summit register a party signs. */
    static final ResourceKey<LootTable> REGISTER = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/summit_register"));

    /**
     * A climbers' cairn: dry stone heaped on the summit, a pole with a white flag, a barrel holding the register, and
     * a sign with the peak's name and height. Verb: summit (find it, name it, sign the register).
     */
    static void cairn(LandmarkPiece piece, Placer p, RandomSource rnd) {
        BlockState[] stones = {Blocks.COBBLESTONE.defaultBlockState(), Blocks.STONE.defaultBlockState(),
                Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF.defaultBlockState()};
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean corner = x != 0 && z != 0;
                boolean front = x == 0 && z == 1;
                BlockState s = stones[rnd.nextInt(stones.length)];
                boolean laid = !corner || rnd.nextFloat() < 0.6f;
                if (front) {
                    p.footing(x, 0, z, s, 8);
                    p.loot(x, 0, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, p.turn(Direction.SOUTH)), REGISTER, rnd);
                } else if (laid) {
                    p.footing(x, 0, z, s, 8);
                    p.set(x, 0, z, s);
                }
            }
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = stones[rnd.nextInt(stones.length)];
            if (d == Direction.SOUTH || rnd.nextFloat() < 0.75f) {
                p.set(d.getStepX(), 1, d.getStepZ(), s);
            }
        }
        p.set(0, 1, 0, stones[rnd.nextInt(stones.length)]);
        p.set(0, 2, 0, stones[rnd.nextInt(stones.length)]);
        p.set(0, 3, 0, Blocks.SPRUCE_FENCE.defaultBlockState());
        p.set(0, 4, 0, Blocks.SPRUCE_FENCE.defaultBlockState());
        p.set(0, 5, 0, Blocks.WHITE_BANNER.defaultBlockState().setValue(BannerBlock.ROTATION, rnd.nextInt(16)));
        p.sign(0, 1, 2, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, p.turn(Direction.SOUTH)),
                SignLines.of(piece.name(), String.format(Locale.ROOT, "Height %,d", piece.origin().getY() - 1)));
    }

    /**
     * The Artificers' storm-watch, where they read the sky from a broad summit: a plinth with a copper post and a
     * lightning rod, three pin footings 7 blocks out at 120 degrees (where the Orrery's storm pins strike), and a
     * fallen arc of one of its rings. The rod stands on a summit that passes the Gale Orrery's test. Verb: call (hold
     * a Storm Lens to the rod in a thunderstorm).
     */
    static void stormWatch(LandmarkPiece piece, Placer p, RandomSource rnd) {
        BlockState[] bricks = {Blocks.STONE_BRICKS.defaultBlockState(), Blocks.CRACKED_STONE_BRICKS.defaultBlockState(),
                Blocks.POLISHED_ANDESITE.defaultBlockState()};
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockState s = bricks[rnd.nextInt(bricks.length)];
                p.footing(x, 0, z, s, 10);
                p.set(x, 0, z, s);
            }
        }
        p.set(0, 1, 0, Blocks.WEATHERED_CUT_COPPER.defaultBlockState());
        p.set(0, 2, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
        double start = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 3; i++) {
            double a = start + i * (Math.PI * 2 / 3);
            int x = (int) Math.round(Math.cos(a) * 7);
            int z = (int) Math.round(Math.sin(a) * 7);
            int y = p.groundY(x, z) - piece.origin().getY();
            p.set(x, y - 1, z, Blocks.OXIDIZED_CHISELED_COPPER.defaultBlockState());
            p.set(x, y, z, Blocks.WEATHERED_COPPER_GRATE.defaultBlockState());
        }
        double arc = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 6; i++) {
            double a = arc + i * 0.3;
            int x = (int) Math.round(Math.cos(a) * 4);
            int z = (int) Math.round(Math.sin(a) * 4);
            int y = p.groundY(x, z) - piece.origin().getY();
            p.set(x, y, z, Blocks.WEATHERED_CUT_COPPER_SLAB.defaultBlockState());
        }
    }
}
