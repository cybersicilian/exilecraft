package com.cybersicilian.exile_wilderness.world.cannon;

import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The Stellar Cannon and the Vigil in vanilla blocks. The gun is deepslate, black and plain, banded in verdigris
 * copper. The Vigil is a dead city of tuff terraces and pale calcite houses under black slate roofs, with bone
 * columns, candles and soul light: the dead keep a cold light and wait.
 */
final class CannonPalette {
    private CannonPalette() {
    }

    // ---- the gun ----------------------------------------------------------------------------------------------------
    static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
    static final BlockState CRACKED_TILES = Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
    static final BlockState LANDS = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    static final BlockState POLISHED = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    static final BlockState CHISELED = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
    static final BlockState BAND = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    static final BlockState LIP = Blocks.WAXED_OXIDIZED_CHISELED_COPPER.defaultBlockState();
    static final BlockState GRATE = Blocks.WAXED_OXIDIZED_COPPER_GRATE.defaultBlockState(); // not a bulb: bulbs are cut (#602)
    static final BlockState CRADLE = Blocks.LODESTONE.defaultBlockState();
    static final BlockState PLINTH = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    static final BlockState HATCH = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    static final BlockState HATCH_RING = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
    static final BlockState RAIL = Blocks.DEEPSLATE_TILE_WALL.defaultBlockState();
    static final BlockState STEP = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    static final BlockState POOL = Blocks.WATER.defaultBlockState();

    // ---- the Vigil --------------------------------------------------------------------------------------------------
    static final BlockState DEEP = Blocks.DEEPSLATE.defaultBlockState();
    static final BlockState ROCK = Blocks.TUFF.defaultBlockState();
    static final BlockState TUFF_BRICKS = Blocks.TUFF_BRICKS.defaultBlockState();
    static final BlockState POLISHED_TUFF = Blocks.POLISHED_TUFF.defaultBlockState();
    static final BlockState CHISELED_TUFF = Blocks.CHISELED_TUFF.defaultBlockState();
    static final BlockState TUFF_STEP = Blocks.POLISHED_TUFF_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    static final BlockState PARAPET = Blocks.TUFF_BRICK_WALL.defaultBlockState();
    static final BlockState HOUSE = Blocks.CALCITE.defaultBlockState();
    static final BlockState CORNER = Blocks.SMOOTH_BASALT.defaultBlockState();
    static final BlockState ROOF = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
    static final BlockState SOUL_LANTERN = Blocks.SOUL_LANTERN.defaultBlockState();
    static final BlockState SOUL_SOIL = Blocks.SOUL_SOIL.defaultBlockState();
    static final BlockState SOUL_FIRE = Blocks.SOUL_FIRE.defaultBlockState();
    static final BlockState BELL = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
    static final BlockState BELL_CROWN = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    static final BlockState BELL_BED = Blocks.POLISHED_BASALT.defaultBlockState();

    /** The barrel's body: tiles with cracked ones among them. */
    static BlockState barrel(int x, int y, int z) {
        return KeepCanvas.roll(x, y, z) < 8 ? CRACKED_TILES : TILES;
    }

    /** Paving: tuff bricks, worn with polished and rough stones. */
    static BlockState paving(int x, int y, int z) {
        int r = KeepCanvas.roll(x, y, z);
        return r < 14 ? POLISHED_TUFF : r < 20 ? ROCK : TUFF_BRICKS;
    }

    /** The island's body: tuff above the deep, deepslate under it. */
    static BlockState rock(int y) {
        return y < 40 ? DEEP : ROCK;
    }

    /** A cluster of one to four lit white candles. */
    static BlockState candles(int count) {
        return Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, Math.max(1, Math.min(4, count)))
                .setValue(CandleBlock.LIT, true);
    }
}
