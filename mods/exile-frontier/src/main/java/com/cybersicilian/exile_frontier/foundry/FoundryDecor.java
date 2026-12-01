package com.cybersicilian.exile_frontier.foundry;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Foundry's dungeon dressing, shared by the Wake Hall, the stair, the Archive and the labyrinth: the crew's
 * remains, candle clusters, arches and cells. Every choice is a hash of the position (through
 * {@link FoundryBuilder#chance} and {@link FoundryBuilder#roll}), so a world always dresses the same way.
 */
final class FoundryDecor {
    private FoundryDecor() {
    }

    /** A skull on the floor, turned to a hashed angle. */
    static void skull(FoundryBuilder b, int x, int y, int z) {
        b.set(x, y, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, b.roll(x, y, z, 16)));
    }

    /** A skull set in a wall niche, looking out of it. */
    static void wallSkull(FoundryBuilder b, int x, int y, int z, Direction looking) {
        b.set(x, y, z, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, looking));
    }

    /** A bone block laid along an axis. */
    static void bones(FoundryBuilder b, int x, int y, int z, Direction.Axis axis) {
        b.set(x, y, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
    }

    /** Someone who never left: a bone block with a skull on it, or a skull alone. */
    static void remains(FoundryBuilder b, int x, int y, int z) {
        if (b.chance(x, y, z, 2)) {
            bones(b, x, y, z, b.chance(x, y + 1, z, 2) ? Direction.Axis.X : Direction.Axis.Z);
            skull(b, x, y + 1, z);
        } else {
            skull(b, x, y, z);
        }
    }

    /** One to four candles, lit or (one time in five) long since out. */
    static BlockState candles(FoundryBuilder b, int x, int y, int z) {
        return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + b.roll(x, y, z, 4))
                .setValue(CandleBlock.LIT, !b.chance(x, y + 7, z, 5));
    }

    static void candleCluster(FoundryBuilder b, int x, int y, int z) {
        b.set(x, y, z, candles(b, x, y, z));
    }

    /** A chain hanging from under y, length blocks long, with a light (or nothing, when null) at its end. */
    static void chainDown(FoundryBuilder b, int x, int y, int z, int length, Block light) {
        for (int i = 1; i <= length; i++) {
            b.set(x, y - i, z, Blocks.CHAIN);
        }
        if (light != null) {
            b.set(x, y - length - 1, z, FoundryBuilder.hanging(light));
        }
    }

    /**
     * A round-headed arch over a three-wide opening between two piers, in the plane through (x, z) along
     * {@code along}: the opening runs from t = 1 to 3 out from the pier at (x, z). Upside-down stairs spring from
     * each pier at {@code spring}, the middle stays open, and a course of {@code lintel} closes it above.
     */
    static void arch(FoundryBuilder b, int x, int z, Direction along, int spring, Block stairs, Block lintel) {
        int sx = along.getStepX();
        int sz = along.getStepZ();
        b.set(x + sx, spring, z + sz, FoundryBuilder.stair(stairs, along.getOpposite(), true));
        b.set(x + 3 * sx, spring, z + 3 * sz, FoundryBuilder.stair(stairs, along, true));
        for (int t = 1; t <= 3; t++) {
            b.set(x + t * sx, spring + 1, z + t * sz, lintel);
        }
    }
}
