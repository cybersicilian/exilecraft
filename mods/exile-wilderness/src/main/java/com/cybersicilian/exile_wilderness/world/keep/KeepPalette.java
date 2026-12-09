package com.cybersicilian.exile_wilderness.world.keep;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Kaplan's Keep in vanilla blocks: blackstone masonry, basalt, magma seams and firelight, chains, and the oak of the
 * Great Span and the throne (bell-frame oak, hauled down from the Grove). Act 10's Core look: black, ember and iron.
 */
final class KeepPalette {
    private KeepPalette() {
    }

    static final BlockState BRICKS = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    static final BlockState CRACKED = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    static final BlockState BLACKSTONE = Blocks.BLACKSTONE.defaultBlockState();
    static final BlockState POLISHED = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    static final BlockState CHISELED = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
    static final BlockState GILDED = Blocks.GILDED_BLACKSTONE.defaultBlockState();
    static final BlockState BASALT = Blocks.POLISHED_BASALT.defaultBlockState();
    static final BlockState RAW_BASALT = Blocks.BASALT.defaultBlockState();
    static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
    static final BlockState DEEPSLATE = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
    static final BlockState GLOW = Blocks.SHROOMLIGHT.defaultBlockState();
    static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
    static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    static final BlockState POST = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
    static final BlockState SPIKE = Blocks.POINTED_DRIPSTONE.defaultBlockState();
    static final BlockState OAK_LOG = Blocks.OAK_LOG.defaultBlockState();
    static final BlockState BEARER = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
    static final BlockState DECK = Blocks.OAK_PLANKS.defaultBlockState();
    static final BlockState SILL = Blocks.DARK_OAK_LOG.defaultBlockState();
    static final BlockState ROOF = Blocks.DARK_OAK_SLAB.defaultBlockState();
    static final BlockState MUD_BRICKS = Blocks.MUD_BRICKS.defaultBlockState();
    static final BlockState COAL = Blocks.COAL_BLOCK.defaultBlockState();
    static final BlockState CAMPFIRE = Blocks.CAMPFIRE.defaultBlockState();
    static final BlockState BARREL = Blocks.BARREL.defaultBlockState();
    static final BlockState CHAIN_BAND = KeepCanvas.axis(Blocks.CHAIN.defaultBlockState(), Direction.Axis.X);
    static final BlockState CLOTH = Blocks.BLACK_WOOL.defaultBlockState();
    static final BlockState EMBLEM = Blocks.RED_WOOL.defaultBlockState();
    static final BlockState EDGE = Blocks.ORANGE_WOOL.defaultBlockState();

    /** Masonry: bricks with cracked and rough ones among them, a polished base course and a trim course every 12. */
    static BlockState wall(int x, int y, int z) {
        if (y == 0 || y == 1 || (y > 0 && y % 12 == 0)) {
            return POLISHED;
        }
        int r = KeepCanvas.roll(x, y, z);
        return r < 10 ? CRACKED : r < 14 ? BLACKSTONE : BRICKS;
    }

    /** Paving: polished blackstone with rough and cracked stones worn into it. */
    static BlockState paving(int x, int y, int z) {
        int r = KeepCanvas.roll(x, y, z);
        return r < 12 ? BLACKSTONE : r < 20 ? CRACKED : POLISHED;
    }

    /** A charcoal clamp's skin: earth and turf over the burning stack, with ember seams. */
    static BlockState clamp(int x, int y, int z) {
        int r = KeepCanvas.roll(x, y, z);
        return r < 8 ? MAGMA : r < 35 ? Blocks.PACKED_MUD.defaultBlockState()
                : r < 60 ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
    }

    static BlockState log(BlockState log, Direction.Axis axis) {
        return KeepCanvas.axis(log, axis);
    }
}
