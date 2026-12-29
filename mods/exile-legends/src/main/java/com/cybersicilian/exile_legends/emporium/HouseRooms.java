package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_legends.emporium.HouseRules.Station;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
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
        if (level.isEmptyBlock(BoulCity.LINK) && BoulCity.enabled(level))
            level.setBlockAndUpdate(BoulCity.LINK,HouseFitting.DIRECTORY.block().defaultBlockState());
        if (data.furnished && level.getBlockState(REGISTER).is(HouseFitting.DIRECTORY.block())) return;
        hall(level, ARCHIVE, 13, 13);
        TwistedArch.raise(level, EXIT);
        for (int side : new int[] {-1, 1}) {
            for (int z : new int[] {-8, -1, 6}) {
                for (int x = 6; x <= 11; x++) {
                    for (int y = 1; y <= 5; y++) put(level, ARCHIVE, side*x,y,z,
                            y == 5 ? FrontierRegistries.BELLBRONZE_BLOCK.get() : HouseFitting.STACK.block());
                }
            }
            for (int z = -10; z <= 7; z += 4) {
                for (int y = 1; y < 9; y++) put(level, ARCHIVE, side*5,y,z,
                        y == 4 ? HouseFitting.LAMP.block() : FrontierRegistries.FOUNDRY_PILLAR.get());
            }
            for (int x = 1; x <= 4; x++) put(level, ARCHIVE, side*x,1,4, CuredWood.PLANKS.get());
            for (int x = 1; x <= 2; x++) put(level, ARCHIVE, side*x,1,-10, FrontierRegistries.POLISHED_FORGE_STONE.get());
        }
        put(level, ARCHIVE, 0,1,-10, FrontierRegistries.CHISELED_FOUNDRY_STONE.get());
        put(level, ARCHIVE, 4,1,5, FrontierRegistries.BELLBRONZE_BLOCK.get());
        put(level, ARCHIVE, 10,1,-4, FrontierRegistries.CUT_FOUNDRY_STONE.get());
        put(level, ARCHIVE, -10,1,-4, FrontierRegistries.CUT_FOUNDRY_STONE.get());
        level.setBlockAndUpdate(REGISTER, HouseFitting.DIRECTORY.block().defaultBlockState());
        DESKS.forEach((pos, station) -> {
            Block block = switch (station) {
                case INK -> HouseFitting.DESK.block();
                case LIGHT -> HouseFitting.LAMP.block();
                case SCALES -> HouseFitting.SCALES.block();
                case TOMB -> HouseFitting.HEADSTONE.block();
                case BELL -> HouseFitting.BELL.block();
                case SEAL -> HouseFitting.SEAL.block();
                case TOWN -> throw new IllegalStateException();
            };
            level.setBlockAndUpdate(pos, block.defaultBlockState());
        });
        data.furnished = true;
        data.setDirty();
    }

    static void hall(ServerLevel level, BlockPos base, int width, int length) {
        Block trim = FrontierRegistries.BELLBRONZE_BLOCK.get();
        Block runner = FrontierRegistries.FORGE_TILES.get();
        Block paving = FrontierRegistries.FOUNDRY_TILES.get();
        Block column = FrontierRegistries.FOUNDRY_PILLAR.get();
        for (int x = -width; x <= width; x++) for (int z = -length; z <= length; z++) {
            boolean rim = Math.abs(x) == width || Math.abs(z) == length;
            put(level, base,x,0,z, Math.abs(x) == 2 ? trim : Math.abs(x) < 2 ? runner : paving);
            put(level, base,x,9,z, x == 0 && z % 3 == 0 ? HouseFitting.LAMP.block() : CuredWood.PLANKS.get());
            if (rim) for (int y = 1; y < 9; y++) put(level, base,x,y,z,
                    y % 4 == 0 ? CuredWood.LOG.get() : (x + z) % 4 == 0 ?
                            y == 3 ? HouseFitting.LAMP.block() : column : HouseFitting.STACK.block());
        }
    }

    static void chamber(ServerLevel level) {
        hall(level, CHAMBER, 9, 16);
        for (int x = -3; x <= 3; x++) for (int z = -8; z <= 8; z++) {
            put(level, CHAMBER,x,1,z, Math.abs(x) == 3 || Math.abs(z) == 8 ?
                    CuredWood.PLANKS.get() : x == 0 ? FrontierRegistries.FORGE_TILES.get() : FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
            if (x == 0 && z % 5 == 0) put(level, CHAMBER,x,2,z, z == 0 ? FrontierRegistries.BELLBRONZE_BLOCK.get() : HouseFitting.LAMP.block());
        }
        for (HouseRules.Seat seat : HouseRules.SEATS) {
            var chair = CuredWood.STAIRS.get().defaultBlockState().setValue(StairBlock.FACING,
                    Direction.fromYRot(seat.yaw()).getOpposite());
            level.setBlockAndUpdate(CHAMBER.offset(seat.x(),1,seat.z()), chair);
        }
        for (int x = -2; x <= 2; x++) for (int z = 13; z <= 15; z++) {
            put(level, CHAMBER,x,2,z, CuredWood.PLANKS.get());
            if (Math.abs(x) == 2 || z == 13) for (int y = 3; y <= 8; y++)
                put(level, CHAMBER,x,y,z, HouseFitting.SCREEN.block());
        }
    }

    private static void put(ServerLevel level, BlockPos base, int x, int y, int z, Block block) {
        level.setBlock(base.offset(x,y,z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
