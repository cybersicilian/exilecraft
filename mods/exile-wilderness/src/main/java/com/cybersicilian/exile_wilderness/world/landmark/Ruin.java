package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import java.util.function.Function;
import com.cybersicilian.exile_wilderness.world.decor.DecorPalettes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * What every landmark builder shares: boxes, footings, a lectern with the copy's book, and the weathering pass (moss,
 * vines, lichen, snow) that makes a ruin look left alone for a generation. One weathering for every landmark, so
 * the rebuilt vanilla structures and our own read as one world.
 */
final class Ruin {
    private Ruin() {
    }

    static void fill(Placer pl, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    pl.set(x, y, z, s);
                }
            }
        }
    }

    /** Fills with a palette drawn per block (stone that is part cracked, part mossy). */
    static void fill(Placer pl, int x0, int y0, int z0, int x1, int y1, int z1, Function<RandomSource, BlockState> palette, RandomSource rnd) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    pl.set(x, y, z, palette.apply(rnd));
                }
            }
        }
    }

    static void clear(Placer pl, int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(pl, x0, y0, z0, x1, y1, z1, Placer.air());
    }

    /** A floor at y with footings under every block, so the building stands on slopes. */
    static void floor(Placer pl, int x0, int z0, int x1, int z1, int y, BlockState top, BlockState footing, int depth) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                pl.set(x, y, z, top);
                pl.footing(x, y, z, footing, depth);
            }
        }
    }

    /** A column from y down to the ground: stilts, posts and pillars. */
    static void post(Placer pl, int x, int y, int z, BlockState s, int depth) {
        pl.set(x, y, z, s);
        pl.footing(x, y, z, s, depth);
    }

    /** A lectern facing the local direction, holding the book. */
    static void lectern(Placer pl, int x, int y, int z, Direction localFacing, ItemStack book) {
        pl.set(x, y, z, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, pl.turn(localFacing))
                .setValue(LecternBlock.HAS_BOOK, true));
        BlockPos p = pl.world(x, y, z);
        if (pl.inside(p) && pl.level.getBlockEntity(p) instanceof LecternBlockEntity be) {
            be.setBook(book);
        }
    }

    /** A fence, wall-less bar or pane joined toward the given local sides (worldgen doesn't update shapes). */
    static BlockState joined(Placer pl, BlockState s, Direction... localSides) {
        for (Direction d : localSides) {
            s = DecorPalettes.with(s, pl.turn(d).getSerializedName(), "true");
        }
        return s;
    }

    /**
     * A stair whose tall side faces the local direction (you climb it walking that way). Properties are set by name,
     * so a decor roof with stair-like state (Macaw's roofs: facing, half) takes them too, and a block without them
     * is left as it is.
     */
    static BlockState stair(Placer pl, BlockState s, Direction local, boolean top) {
        s = DecorPalettes.with(s, "facing", pl.turn(local).getSerializedName());
        return DecorPalettes.with(s, "half", top ? "top" : "bottom");
    }

    /**
     * A door from the style's palette in a doorway, both halves, facing out along the local direction; a palette
     * whose door falls back to air leaves the doorway open.
     */
    static void door(Placer pl, ResourceLocation style, int x, int y, int z, Direction localOut, RandomSource rnd) {
        BlockState lower = pl.decor(style, "door", localOut, rnd, Blocks.AIR.defaultBlockState());
        pl.set(x, y, z, DecorPalettes.with(lower, "half", "lower"));
        pl.set(x, y + 1, z, DecorPalettes.with(lower, "half", "upper"));
    }

    /** The rustic roof piece (Macaw's roof in the landmark's wood), stair-shaped so {@link #stair} orients it. */
    static BlockState roof(Placer pl, RandomSource rnd) {
        return pl.decor(DecorStyles.RUSTIC, "roof", null, rnd, Blocks.SPRUCE_STAIRS.defaultBlockState());
    }

    /** A bed from the style's palette: foot at the position, head one block toward the local direction. */
    static void bed(Placer pl, ResourceLocation style, int x, int y, int z, Direction localToHead, RandomSource rnd, Block fallback) {
        BlockState s = pl.decor(style, "bed", localToHead, rnd,
                DecorPalettes.with(fallback.defaultBlockState(), "facing", pl.turn(localToHead).getSerializedName()));
        pl.set(x, y, z, DecorPalettes.with(s, "part", "foot"));
        pl.set(x + localToHead.getStepX(), y, z + localToHead.getStepZ(), DecorPalettes.with(s, "part", "head"));
    }

    static BlockState stoneBrick(RandomSource rnd) {
        float f = rnd.nextFloat();
        if (f < 0.5f) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        } else if (f < 0.72f) {
            return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        } else if (f < 0.92f) {
            return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }
        return Blocks.COBBLESTONE.defaultBlockState();
    }

    static BlockState verdigris(RandomSource rnd) {
        float f = rnd.nextFloat();
        if (f < 0.5f) {
            return Blocks.OXIDIZED_COPPER.defaultBlockState();
        } else if (f < 0.8f) {
            return Blocks.WEATHERED_COPPER.defaultBlockState();
        }
        return Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
    }

    /**
     * Weathers everything in the box: snow on open tops where it's cold, moss carpet on low open floors, vines on
     * outside walls and glow lichen inside. {@code indoors} says which local columns are under a roof.
     */
    static void weather(Placer pl, RandomSource rnd, int x0, int y0, int z0, int x1, int y1, int z1,
                        float vines, float moss, ColumnTest indoors) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean in = indoors.test(x, z);
                for (int y = y0; y <= y1; y++) {
                    BlockPos p = pl.world(x, y, z);
                    if (!pl.inside(p)) {
                        continue;
                    }
                    BlockState s = pl.level.getBlockState(p);
                    if (s.isAir() || !s.isSolid()) {
                        continue;
                    }
                    BlockPos up = p.above();
                    boolean openAbove = pl.inside(up) && pl.level.getBlockState(up).isAir();
                    if (openAbove && pl.level.canSeeSky(up) && pl.level.getBiome(up).value().coldEnoughToSnow(up)) {
                        if (rnd.nextFloat() < 0.75f) {
                            pl.level.setBlock(up, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + rnd.nextInt(2)), 2);
                        }
                        continue;
                    }
                    if (openAbove && !in && y <= y0 + 2 && rnd.nextFloat() < moss) {
                        pl.level.setBlock(up, Blocks.MOSS_CARPET.defaultBlockState(), 2);
                    }
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        BlockPos side = p.relative(d);
                        if (!pl.inside(side) || !pl.level.getBlockState(side).isAir()) {
                            continue;
                        }
                        if (rnd.nextFloat() < (in ? vines * 0.5f : vines)) {
                            BlockState plant = in
                                    ? Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false)
                                            .setValue(VineBlock.getPropertyForFace(d.getOpposite()), true)
                                    : Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(d.getOpposite()), true);
                            pl.level.setBlock(side, plant, 2);
                        }
                    }
                }
            }
        }
    }

    interface ColumnTest {
        boolean test(int x, int z);
    }
}
