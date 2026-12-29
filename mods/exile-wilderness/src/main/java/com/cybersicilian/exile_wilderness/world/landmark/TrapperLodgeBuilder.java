package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The trapper's lodge (replaces vanilla's igloo): a spruce log cabin sunk a step into the snow, a cold hearth and a
 * stone chimney, furs on the floor, a woodpile against the wall. A trapdoor in the floor drops to the cold cellar,
 * lined with packed ice, where the last of the stores were put down. The trapper's journal says the cold comes from
 * the Outlands now, and something walks in it.
 *
 * <p>Local frame: origin on the snow at the cabin's centre; the floor at y -2 (a step down from the snow); the door toward +z.
 */
final class TrapperLodgeBuilder {
    static final int RX = 4;
    static final int RZ = 3;

    private TrapperLodgeBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState wallX = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState wallZ = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();

        Ruin.clear(pl, -RX - 1, -1, -RZ - 1, RX + 3, 8, RZ + 2);
        Ruin.floor(pl, -RX, -RZ, RX, RZ, -2, planks, Blocks.COBBLESTONE.defaultBlockState(), 8);
        // Walls: horizontal logs between upright corners (the log axis follows the wall), from the sunk floor up.
        for (int y = -1; y <= 2; y++) {
            for (int x = -RX; x <= RX; x++) {
                for (int z = -RZ; z <= RZ; z++) {
                    boolean ex = Math.abs(x) == RX;
                    boolean ez = Math.abs(z) == RZ;
                    if (!ex && !ez) {
                        continue;
                    }
                    if (ex && ez) {
                        pl.set(x, y, z, log);
                        continue;
                    }
                    if (z == RZ && x == 0 && y >= -1 && y <= 0) {
                        continue; // door
                    }
                    if (y == 1 && ((ex && z == 0) || (ez && Math.abs(x) == 2))) {
                        Direction side = ex ? (x < 0 ? Direction.WEST : Direction.EAST)
                                : (z < 0 ? Direction.NORTH : Direction.SOUTH);
                        pl.decor(DecorStyles.RUSTIC, "camp_shutter", x, y, z, side, rnd, Blocks.GLASS_PANE.defaultBlockState());
                        continue;
                    }
                    pl.set(x, y, z, ez ? wallX : wallZ);
                }
            }
        }
        // The door itself: with the doorway left open the lodge never closed into a room (2026-12-10, #3198).
        Ruin.door(pl, DecorStyles.RUSTIC, 0, -1, RZ, Direction.SOUTH, rnd);
        // A step down inside the door.
        pl.set(0, -2, RZ + 1, Ruin.stair(pl, Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
        pl.footing(0, -2, RZ + 1, Blocks.COBBLESTONE.defaultBlockState(), 6);
        // Roof: a low gable, ridge along x; the snow pass covers it.
        for (int z = -RZ - 1; z <= RZ + 1; z++) {
            int y = 3 + (RZ + 1 - Math.abs(z)) / 2;
            for (int x = -RX - 1; x <= RX + 1; x++) {
                pl.set(x, y, z, z == 0 ? planks : Ruin.stair(pl, Ruin.roof(pl, rnd), z < 0 ? Direction.SOUTH : Direction.NORTH, false));
            }
            for (int yy = 3; yy < y; yy++) {
                pl.set(-RX, yy, z, planks);
                pl.set(RX, yy, z, planks);
            }
        }
        // The hearth and its chimney through the roof.
        pl.set(-RX + 1, -1, -RZ + 1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        for (int y = -1; y <= 6; y++) {
            pl.set(-RX + 1, y, -RZ, Blocks.COBBLESTONE.defaultBlockState());
        }
        pl.set(-RX + 1, 2, -RZ + 1, Blocks.COBBLESTONE.defaultBlockState());

        // Inside: the bed, furs, the journal, a barrel.
        Ruin.bed(pl, DecorStyles.RUSTIC, RX - 2, -1, -RZ + 1, Direction.EAST, rnd, Blocks.BROWN_BED);
        // Leave the cellar hatch, doorway and bed approach clear. The basket hangs on the west wall.
        pl.decor(DecorStyles.RUSTIC, "camp_table", -2, -1, 0, Direction.EAST, rnd, Blocks.SPRUCE_SLAB.defaultBlockState());
        pl.decor(DecorStyles.RUSTIC, "camp_seat", -2, -1, 1, Direction.NORTH, rnd, Blocks.SPRUCE_STAIRS.defaultBlockState());
        pl.decor(DecorStyles.RUSTIC, "camp_wash", -3, -1, 1, Direction.EAST, rnd, Placer.air());
        pl.decor(DecorStyles.RUSTIC, "camp_basket", -3, 0, -1, Direction.EAST, rnd, Placer.air());
        pl.decor(DecorStyles.RUSTIC, "camp_mat", 0, -1, 2, null, rnd, Blocks.BROWN_CARPET.defaultBlockState());
        for (int i = 0; i < 6; i++) {
            int x = rnd.nextInt(2 * RX - 1) - RX + 1;
            int z = rnd.nextInt(2 * RZ - 1) - RZ + 1;
            if (pl.inside(pl.world(x, -1, z)) && pl.get(x, -1, z).isAir() && !(x == 0 && z == 0)) {
                pl.decor(DecorStyles.RUSTIC, "rug", x, -1, z, null, rnd, rnd.nextBoolean() ? Blocks.WHITE_CARPET.defaultBlockState() : Blocks.BROWN_CARPET.defaultBlockState());
            }
        }
        Ruin.lectern(pl, RX - 1, -1, RZ - 1, Direction.WEST, LandmarkLore.trapperJournal(piece, RandomSource.create(piece.seed)));
        pl.decor(DecorStyles.RUSTIC, "store", -RX + 1, -1, RZ - 1, null, rnd, Blocks.BARREL.defaultBlockState());
        pl.furnish(DecorStyles.RUSTIC, "camp_seat", RX - 2, -1, RZ - 1, Direction.EAST, rnd);
        pl.furnish(DecorStyles.RUSTIC, "lamp_hanging", 0, 2, 0, null, rnd);

        // The cold cellar under the floor: a trapdoor, a ladder, packed ice, the stores.
        Ruin.fill(pl, -3, -8, -3, 3, -3, 3, Blocks.PACKED_ICE.defaultBlockState());
        Ruin.clear(pl, -2, -6, -2, 2, -4, 2);
        Ruin.fill(pl, 0, -6, -1, 0, -4, -1, Blocks.SPRUCE_LOG.defaultBlockState());
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        for (int y = -6; y <= -3; y++) {
            pl.set(0, y, 0, ladder);
        }
        pl.set(0, -2, 0, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, pl.turn(Direction.SOUTH))
                .setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.OPEN, false));
        pl.loot(2, -6, -2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), BuiltInLootTables.IGLOO_CHEST, rnd);
        pl.decor(DecorStyles.RUSTIC, "store", -2, -6, -2, null, rnd, Blocks.BARREL.defaultBlockState());
        pl.set(-2, -6, 2, Blocks.POWDER_SNOW.defaultBlockState());
        pl.set(2, -6, 2, Blocks.SNOW_BLOCK.defaultBlockState());

        // The woodpile against the east wall.
        for (int z = -2; z <= 1; z++) {
            int h = 1 + rnd.nextInt(2);
            for (int y = -1; y < -1 + h; y++) {
                pl.set(RX + 1, y, z, wallX);
            }
            pl.footing(RX + 1, -1, z, Blocks.COBBLESTONE.defaultBlockState(), 6);
        }

        Ruin.weather(pl, rnd, -RX - 1, -2, -RZ - 1, RX + 2, 8, RZ + 1, 0.02f, 0f, (x, z) -> Math.abs(x) < RX && Math.abs(z) < RZ);
    }
}
