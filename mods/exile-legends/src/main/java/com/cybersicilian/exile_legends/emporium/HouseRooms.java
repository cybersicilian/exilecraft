package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.emporium.HouseRules.Station;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;

/** The public archive and an isolated gallery. Nothing is built in Rhev's shop. */
final class HouseRooms {
    private HouseRooms() {}
    static final BlockPos ARCHIVE = new BlockPos(0, 64, 0);
    static final BlockPos EXIT = ARCHIVE.offset(0, 1, 10);
    static final BlockPos CHAMBER = ARCHIVE.offset(0, 0, 256);
    static final BlockPos GALLERY = CHAMBER.offset(0, 3, 14);
    static final Map<BlockPos, Station> DESKS = Map.of(
            ARCHIVE.offset(-4, 1, 4), Station.INK,
            ARCHIVE.offset(-10, 2, -4), Station.LIGHT,
            ARCHIVE.offset(10, 2, -4), Station.SCALES,
            ARCHIVE.offset(0, 2, -10), Station.TOMB,
            ARCHIVE.offset(4, 2, 5), Station.BELL,
            ARCHIVE.offset(0, 1, -8), Station.SEAL);
    static final BlockPos REGISTER = ARCHIVE.offset(0, 1, 0);

    static void furnish(ServerLevel level, HouseData data) {
        if (data.furnished && level.getBlockState(REGISTER).is(Blocks.LODESTONE)) return;
        hall(level, ARCHIVE, 13, 13);
        TwistedArch.raise(level, EXIT);
        for (int side : new int[] {-1, 1}) {
            for (int z : new int[] {-8, -1, 6}) {
                for (int x = 6; x <= 11; x++) {
                    for (int y = 1; y <= 5; y++) put(level, ARCHIVE, side*x,y,z,
                            y == 5 ? Blocks.WAXED_CUT_COPPER : Blocks.BOOKSHELF);
                }
            }
            for (int z = -10; z <= 7; z += 4) {
                for (int y = 1; y < 9; y++) put(level, ARCHIVE, side*5,y,z,
                        y == 4 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.DEEPSLATE_TILES);
            }
            for (int x = 1; x <= 4; x++) put(level, ARCHIVE, side*x,1,4, Blocks.DARK_OAK_PLANKS);
            for (int x = 1; x <= 2; x++) put(level, ARCHIVE, side*x,1,-10, Blocks.POLISHED_BLACKSTONE);
        }
        put(level, ARCHIVE, 0,1,-10, Blocks.CHISELED_POLISHED_BLACKSTONE);
        put(level, ARCHIVE, 4,1,5, Blocks.WAXED_CUT_COPPER);
        put(level, ARCHIVE, 10,1,-4, Blocks.CHISELED_TUFF);
        put(level, ARCHIVE, -10,1,-4, Blocks.CHISELED_TUFF);
        level.setBlockAndUpdate(REGISTER, Blocks.LODESTONE.defaultBlockState());
        DESKS.forEach((pos, station) -> {
            Block block = switch (station) {
                case INK -> Blocks.BLACK_CONCRETE;
                case LIGHT -> Blocks.SEA_LANTERN;
                case SCALES -> Blocks.GOLD_BLOCK;
                case TOMB -> Blocks.SKELETON_SKULL;
                case BELL -> Blocks.BELL;
                case SEAL -> Blocks.RED_TERRACOTTA;
                case TOWN -> throw new IllegalStateException();
            };
            level.setBlockAndUpdate(pos, block.defaultBlockState());
        });
        data.furnished = true;
        data.setDirty();
    }

    private static void hall(ServerLevel level, BlockPos base, int width, int length) {
        for (int x = -width; x <= width; x++) for (int z = -length; z <= length; z++) {
            boolean rim = Math.abs(x) == width || Math.abs(z) == length;
            put(level, base,x,0,z, Math.abs(x) == 2 ? Blocks.WAXED_CUT_COPPER :
                    Math.abs(x) < 2 ? Blocks.RED_WOOL : Blocks.POLISHED_DEEPSLATE);
            put(level, base,x,9,z, x == 0 && z % 3 == 0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.DARK_OAK_PLANKS);
            if (rim) for (int y = 1; y < 9; y++) put(level, base,x,y,z,
                    y % 4 == 0 ? Blocks.DARK_OAK_LOG : (x + z) % 4 == 0 ?
                            y == 3 ? Blocks.OCHRE_FROGLIGHT : Blocks.DEEPSLATE_TILES : Blocks.BOOKSHELF);
        }
    }

    static void chamber(ServerLevel level) {
        hall(level, CHAMBER, 9, 16);
        for (int x = -3; x <= 3; x++) for (int z = -8; z <= 8; z++) {
            put(level, CHAMBER,x,1,z, Math.abs(x) == 3 || Math.abs(z) == 8 ?
                    Blocks.DARK_OAK_PLANKS : x == 0 ? Blocks.RED_WOOL : Blocks.MANGROVE_PLANKS);
            if (x == 0 && z % 5 == 0) put(level, CHAMBER,x,2,z, z == 0 ? Blocks.GOLD_BLOCK : Blocks.LANTERN);
        }
        for (HouseRules.Seat seat : HouseRules.SEATS) {
            var chair = Blocks.CRIMSON_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
                    Direction.fromYRot(seat.yaw()).getOpposite());
            level.setBlockAndUpdate(CHAMBER.offset(seat.x(),1,seat.z()), chair);
        }
        for (int x = -2; x <= 2; x++) for (int z = 13; z <= 15; z++) {
            put(level, CHAMBER,x,2,z, Blocks.DARK_OAK_PLANKS);
            if (Math.abs(x) == 2 || z == 13) for (int y = 3; y <= 8; y++)
                put(level, CHAMBER,x,y,z, Blocks.BARRIER);
        }
    }

    private static void put(ServerLevel level, BlockPos base, int x, int y, int z, Block block) {
        level.setBlock(base.offset(x,y,z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
