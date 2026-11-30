package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The Hollowed watch (replaces vanilla's pillager outpost): a blackened timber tower on a deepslate base, black
 * banners for the Hollow Star, every lamp put out. Round it: the raiders' tents, a woodpile, and an empty cage
 * where they kept a captive. Pillagers still hold it (the structure's spawn override). The creed on its top floor
 * is the first the player hears of the Hollow Star.
 *
 * <p>Local frame: origin on the ground at the tower's centre; the door toward +z.
 */
final class HollowedWatchBuilder {
    static final int R = 3;
    static final int TOP = 18;

    private HollowedWatchBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState planks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState base = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        BlockState fence = Blocks.DARK_OAK_FENCE.defaultBlockState();

        Ruin.clear(pl, -R - 1, 0, -R - 1, R + 1, TOP + 5, R + 1);
        Ruin.floor(pl, -R - 1, -R - 1, R + 1, R + 1, -1, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), base, 12);

        // The shaft: corner logs, a deepslate skirt, timber above, arrow slits, floors every six with a ladder hole.
        for (int y = 0; y < TOP; y++) {
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    boolean ex = Math.abs(x) == R;
                    boolean ez = Math.abs(z) == R;
                    if (!ex && !ez) {
                        continue;
                    }
                    if (ex && ez) {
                        pl.set(x, y, z, log);
                        continue;
                    }
                    if (z == R && x == 0 && y <= 1) {
                        continue; // the door
                    }
                    if ((x == 0 || z == 0) && y % 6 == 3 && !(x == R && z == 0)) {
                        continue; // arrow slits
                    }
                    pl.set(x, y, z, y < 4 ? (rnd.nextFloat() < 0.25f ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : base) : planks);
                }
            }
        }
        for (int fl = 6; fl <= TOP; fl += 6) {
            for (int x = -R + 1; x <= R - 1; x++) {
                for (int z = -R + 1; z <= R - 1; z++) {
                    if (x == R - 1 && z == 0) {
                        continue;
                    }
                    pl.set(x, fl, z, planks);
                }
            }
        }
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.WEST));
        for (int y = 0; y <= TOP; y++) {
            pl.set(R - 1, y, 0, ladder);
        }
        // The top: a platform overhanging the shaft, a fenced rail, corner posts and a slab roof.
        for (int x = -R - 1; x <= R + 1; x++) {
            for (int z = -R - 1; z <= R + 1; z++) {
                if (x == R - 1 && z == 0) {
                    continue;
                }
                pl.set(x, TOP, z, planks);
                boolean rim = Math.abs(x) == R + 1 || Math.abs(z) == R + 1;
                boolean corner = Math.abs(x) == R + 1 && Math.abs(z) == R + 1;
                if (corner) {
                    for (int y = TOP + 1; y <= TOP + 3; y++) {
                        pl.set(x, y, z, log);
                    }
                } else if (rim) {
                    Direction a = Math.abs(x) == R + 1 ? Direction.NORTH : Direction.EAST;
                    pl.set(x, TOP + 1, z, Ruin.joined(pl, fence, a, a.getOpposite()));
                }
                pl.set(x, TOP + 4, z, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
        // Black banners for the Star, one down each face.
        for (Direction d : new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST}) {
            int bx = d.getStepX() * (R + 1);
            int bz = d.getStepZ() * (R + 1);
            pl.set(bx, TOP - 2, bz, Blocks.BLACK_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, pl.turn(d)));
        }

        // Inside: the store on the first floor, the creed at the top, put-out lanterns.
        pl.loot(-R + 1, 7, -R + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.PILLAGER_OUTPOST, rnd);
        Ruin.lectern(pl, -R + 1, TOP - 5, R - 1, Direction.EAST, LandmarkLore.hollowedCreed(piece, RandomSource.create(piece.seed)));
        pl.decor(DecorStyles.RUIN, "store", -R + 1, 1, -R + 1, null, rnd, Blocks.BARREL.defaultBlockState());
        pl.furnish(DecorStyles.RUIN, "pot", R - 1, 1, -R + 1, null, rnd);
        pl.furnish(DecorStyles.RUIN, "lamp_table", -R + 2, TOP - 5, R - 1, null, rnd);
        pl.set(0, TOP + 1, 0, Blocks.TINTED_GLASS.defaultBlockState()); // the unlit beacon
        pl.set(0, TOP + 2, 0, Blocks.CRYING_OBSIDIAN.defaultBlockState());

        // The camp: two tents, a woodpile and the empty cage.
        tent(pl, rnd, -9, 4);
        tent(pl, rnd, 8, 6);
        for (int z = -2; z <= 0; z++) {
            for (int y = 0; y <= rnd.nextInt(2); y++) {
                pl.set(7, y, z, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                pl.set(8, y, z, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            pl.footing(7, 0, z, base, 6);
            pl.footing(8, 0, z, base, 6);
        }
        cage(pl, rnd, -7, -8);

        Ruin.weather(pl, rnd, -R - 1, -1, -R - 1, R + 1, TOP + 4, R + 1, 0.05f, 0f, (x, z) -> Math.abs(x) < R && Math.abs(z) < R);
    }

    /** An A-frame of grey and black wool, five long, on its own footing. */
    private static void tent(Placer pl, RandomSource rnd, int cx, int cz) {
        BlockState a = Blocks.GRAY_WOOL.defaultBlockState();
        BlockState b = Blocks.BLACK_WOOL.defaultBlockState();
        for (int z = cz - 2; z <= cz + 2; z++) {
            for (int dx = -2; dx <= 2; dx++) {
                int y = 2 - Math.abs(dx);
                pl.set(cx + dx, y, z, rnd.nextFloat() < 0.3f ? b : a);
                if (Math.abs(dx) == 2) {
                    pl.footing(cx + dx, 0, z, Blocks.DIRT.defaultBlockState(), 5);
                }
                for (int yy = 0; yy < y; yy++) {
                    if (z != cz - 2 && z != cz + 2) {
                        pl.set(cx + dx, yy, z, Placer.air());
                    }
                }
            }
        }
        pl.set(cx, 0, cz, Blocks.BLACK_CARPET.defaultBlockState());
    }

    /** Three by three of iron bars on a deepslate floor; the captive is gone. */
    private static void cage(Placer pl, RandomSource rnd, int cx, int cz) {
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                pl.set(cx + dx, -1, cz + dz, Blocks.DEEPSLATE_TILES.defaultBlockState());
                pl.footing(cx + dx, -1, cz + dz, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 5);
                pl.set(cx + dx, 3, cz + dz, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                if (dx == 0 && dz == 0) {
                    continue;
                }
                Direction[] sides = Math.abs(dx) == 1 && Math.abs(dz) == 1
                        ? new Direction[]{dx > 0 ? Direction.WEST : Direction.EAST, dz > 0 ? Direction.NORTH : Direction.SOUTH}
                        : dx == 0 ? new Direction[]{Direction.EAST, Direction.WEST} : new Direction[]{Direction.NORTH, Direction.SOUTH};
                for (int y = 0; y <= 2; y++) {
                    if (dx == 0 && dz == 1 && y <= 1) {
                        continue; // bent open
                    }
                    pl.set(cx + dx, y, cz + dz, Ruin.joined(pl, bars, sides));
                }
            }
        }
        pl.set(cx, 0, cz, Blocks.COBWEB.defaultBlockState());
    }
}
