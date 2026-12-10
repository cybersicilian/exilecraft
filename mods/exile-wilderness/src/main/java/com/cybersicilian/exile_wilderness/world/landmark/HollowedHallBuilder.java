package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The Hollowed hall (replaces vanilla's woodland mansion): a two-storey dark-oak manor on a cobblestone plinth,
 * a gabled roof, black banners for the Hollow Star, every window shuttered. A hall runs through the ground floor
 * past a long table; a stair climbs to the gallery, where the order's creed is kept. Evokers and vindicators hold
 * it (the structure's spawn override). The chests keep the mansion's table, which the progression pack remaps to act 2.
 *
 * <p>Local frame: origin on the ground at the hall's centre; the door toward +z.
 */
final class HollowedHallBuilder {
    static final int RX = 8;
    static final int RZ = 6;
    private static final int STOREY = 5;

    private HollowedHallBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState planks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState plinth = Blocks.COBBLESTONE.defaultBlockState();

        Ruin.clear(pl, -RX - 2, 0, -RZ - 2, RX + 2, 2 * STOREY + 6, RZ + 2);
        Ruin.floor(pl, -RX - 1, -RZ - 1, RX + 1, RZ + 1, -1, Blocks.STONE_BRICKS.defaultBlockState(), plinth, 12);
        Ruin.fill(pl, -RX, 0, -RZ, RX, 0, RZ, planks);

        // Walls: corner and mid-wall logs, a cobblestone skirt, dark-oak planks; shuttered (blocked) windows.
        for (int y = 1; y < 2 * STOREY; y++) {
            for (int x = -RX; x <= RX; x++) {
                for (int z = -RZ; z <= RZ; z++) {
                    boolean ex = Math.abs(x) == RX;
                    boolean ez = Math.abs(z) == RZ;
                    if (!ex && !ez) {
                        continue;
                    }
                    if ((ex && ez) || (x % 4 == 0 && y % STOREY != 0)) {
                        pl.set(x, y, z, log);
                    } else if (z == RZ && Math.abs(x) <= 1 && y <= 3) {
                        continue; // the double door
                    } else if (y % STOREY == 3 && (x + z) % 2 == 0) {
                        pl.set(x, y, z, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState()); // shuttered window
                    } else {
                        pl.set(x, y, z, y < 3 ? (rnd.nextFloat() < 0.3f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : plinth) : planks);
                    }
                }
            }
        }
        // The double door hung in its doorway, the lintel course filled: left open, the hall never read as a room (#3198).
        for (int x = -1; x <= 1; x += 2) {   // x = 0 is the mid-wall log between the leaves
            Ruin.door(pl, DecorStyles.RUSTIC, x, 1, RZ, Direction.SOUTH, rnd);
            pl.set(x, 3, RZ, planks);
        }
        // The upper floor, with a well for the stair at the back (+x, -z).
        for (int x = -RX + 1; x <= RX - 1; x++) {
            for (int z = -RZ + 1; z <= RZ - 1; z++) {
                if (x >= RX - 3 && z <= -RZ + 3) {
                    continue;
                }
                pl.set(x, STOREY, z, planks);
            }
        }
        for (int i = 0; i < 4; i++) {
            pl.set(RX - 4 + i, 1 + i, -RZ + 1, Ruin.stair(pl, Blocks.DARK_OAK_STAIRS.defaultBlockState(), Direction.EAST, false));
        }
        // A steep gable, ridge along x, over the top floor.
        int top = 2 * STOREY;
        for (int z = -RZ - 1; z <= RZ + 1; z++) {
            int y = top + (RZ + 1 - Math.abs(z)) * 2 / 3;
            for (int x = -RX - 1; x <= RX + 1; x++) {
                pl.set(x, y, z, z == 0 ? planks : Ruin.stair(pl, Ruin.roof(pl, rnd), z < 0 ? Direction.SOUTH : Direction.NORTH, false));
            }
            for (int yy = top; yy < y; yy++) {
                pl.set(-RX, yy, z, planks);
                pl.set(RX, yy, z, planks);
            }
        }

        // Ground floor: the long table and chairs, a store, put-out lamps, the mansion's chests.
        for (int x = -4; x <= 2; x++) {
            pl.set(x, 1, 0, Blocks.DARK_OAK_FENCE.defaultBlockState());
            pl.set(x, 2, 0, Blocks.DARK_OAK_PRESSURE_PLATE.defaultBlockState());
            pl.footing(x, 1, 0, planks, 0);
            pl.furnish(DecorStyles.RUIN, "chair", x, 1, -2, Direction.SOUTH, rnd);
            pl.furnish(DecorStyles.RUIN, "chair", x, 1, 2, Direction.NORTH, rnd);
        }
        pl.loot(-RX + 1, 1, -RZ + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.WOODLAND_MANSION, rnd);
        pl.loot(-RX + 2, 1, -RZ + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.WOODLAND_MANSION, rnd);
        pl.decor(DecorStyles.RUIN, "store", -RX + 1, 1, RZ - 1, null, rnd, Blocks.BARREL.defaultBlockState());
        pl.furnish(DecorStyles.RUIN, "lamp_hanging", 0, STOREY - 1, 0, null, rnd);
        // Upper gallery: the creed, a lamp, a captive's cell of bars.
        Ruin.lectern(pl, -RX + 1, STOREY + 1, RZ - 1, Direction.EAST, LandmarkLore.hollowedCreed(piece, RandomSource.create(piece.seed)));
        pl.furnish(DecorStyles.RUIN, "lamp_table", -RX + 2, STOREY + 1, RZ - 1, null, rnd);
        pl.loot(-RX + 1, STOREY + 1, -RZ + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH)),
                BuiltInLootTables.WOODLAND_MANSION, rnd);

        // Banners for the Star either side of the door, and a step up to it.
        for (int dx : new int[]{-3, 3}) {
            pl.set(dx, 3, RZ + 1, Blocks.BLACK_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, pl.turn(Direction.SOUTH)));
        }
        pl.set(0, 0, RZ + 1, Ruin.stair(pl, Blocks.COBBLESTONE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
        pl.set(1, 0, RZ + 1, Ruin.stair(pl, Blocks.COBBLESTONE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
        pl.set(-1, 0, RZ + 1, Ruin.stair(pl, Blocks.COBBLESTONE_STAIRS.defaultBlockState(), Direction.SOUTH, false));

        Ruin.weather(pl, rnd, -RX - 1, -1, -RZ - 1, RX + 1, top + 4, RZ + 1, 0.06f, 0f, (x, z) -> Math.abs(x) < RX && Math.abs(z) < RZ);
    }
}
