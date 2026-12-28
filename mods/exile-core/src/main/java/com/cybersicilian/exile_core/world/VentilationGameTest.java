package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.house.RoomCards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VentilationGameTest {
    private VentilationGameTest() {}

    private static void door(ServerLevel level, BlockPos at, boolean open) {
        var state = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST)
                .setValue(DoorBlock.OPEN, open);
        level.setBlock(at, state, Block.UPDATE_CLIENTS);
        level.setBlock(at.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void openingBetweenTwoRoomsUpdatesBothCaches(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var o = h.absolutePos(new BlockPos(1, 1, 1));
        var wall = o.offset(2, 1, 2);
        var a = wall.west();
        var b = wall.east();
        try {
            TestRooms.stoneBox(level, o);
            for (int z = 0; z <= 3; z++) for (int y = 1; y <= 3; y++)
                level.setBlock(o.offset(2, y, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            door(level, wall, false);
            level.setBlockAndUpdate(a.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(a.north().below(), Blocks.WATER_CAULDRON.defaultBlockState());
            level.setBlockAndUpdate(a.south().below(), Blocks.WATER_CAULDRON.defaultBlockState());
            level.setBlockAndUpdate(b.below(), Blocks.BLUE_ICE.defaultBlockState());
            var warm = RoomClimates.nearby(level, a, false);
            var cool = RoomClimates.nearby(level, b, false);
            var original = RoomCards.enclosedAt(level, b);
            h.assertTrue(original != null && original.climate().ventilation().sharedFaces() == 0, "closed");
            door(level, wall, true);
            var aired = RoomCards.enclosedAt(level, b);
            h.assertTrue(aired != null && aired.volume() == original.volume(), "rooms stay distinct");
            h.assertTrue(aired.climate().ventilation().sharedFaces() == 2, "door height without double counting");
            var x = RoomClimates.nearby(level, a, false);
            var y = RoomClimates.nearby(level, b, false);
            h.assertTrue(x.tempC() < warm.tempC() && y.tempC() > cool.tempC(), "heat flows both ways");
            h.assertTrue(x.humidity() < warm.humidity() && y.humidity() > cool.humidity(), "moisture follows");
            level.setBlockAndUpdate(a.below(), Blocks.STONE.defaultBlockState());
            h.assertTrue(RoomClimates.nearby(level, b, false).tempC() < y.tempC(), "neighbour heat source removed");
            door(level, wall, false);
            h.assertTrue(RoomClimates.nearby(level, b, false).equals(cool), "closing restores baseline");
        } finally {
            TestRooms.clear(level, o);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void roofHatchDrawsOutsideAirUnlessBlocked(GameTestHelper h) {
        var level = h.getLevel();
        var o = h.absolutePos(new BlockPos(1, 1, 1));
        var at = o.offset(2, 1, 2);
        var vent = at.above(3);
        try {
            TestRooms.stoneBox(level, o);
            level.setBlockAndUpdate(at.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            var hatch = Blocks.OAK_TRAPDOOR.defaultBlockState();
            level.setBlockAndUpdate(vent, hatch);
            var closed = RoomClimates.effectsAt(level, at);
            level.setBlockAndUpdate(vent, hatch.setValue(TrapDoorBlock.OPEN, true));
            var open = RoomClimates.effectsAt(level, at);
            h.assertTrue(open.ventilation().outsideFaces() == 1, "open roof hatch");
            var out = new RoomClimate.Outdoor(10, .6);
            h.assertTrue(RoomClimate.read(open, out, 0).tempC() < RoomClimate.read(closed, out, 0).tempC(), "heat escapes");
            level.setBlockAndUpdate(vent.above(), Blocks.STONE.defaultBlockState());
            h.assertTrue(RoomClimates.effectsAt(level, at).ventilation().outsideFaces() == 0, "blocked far side");
        } finally {
            level.removeBlock(vent.above(), false);
            TestRooms.clear(level, o);
        }
        h.succeed();
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> p, String name) {
        return state.setValue(p, p.getValue(name).orElseThrow());
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void openWindowsAndLockedWindows(GameTestHelper h) {
        h.assertTrue(RoomAirflow.axis(Blocks.GLASS_PANE.defaultBlockState()) == null, "fixed glass");
        var window = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("mcwwindows:oak_four_window"));
        if (window.isEmpty()) {
            ExileCore.LOGGER.info("openWindowsAndLockedWindows: needs Macaw's Windows");
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var o = h.absolutePos(new BlockPos(1, 1, 1));
        var at = o.offset(2, 2, 2);
        try {
            TestRooms.stoneBox(level, o);
            var def = window.get().getStateDefinition();
            var facing = def.getProperty("facing");
            var latch = def.getProperty("windowstate");
            var state = set(window.get().defaultBlockState(), facing, "east");
            for (String mode : new String[]{"closed", "open_left", "locked", "open_right", "closed"}) {
                level.setBlock(at.east(2), set(state, latch, mode), Block.UPDATE_CLIENTS);
                level.setBlock(at.west(2), set(set(state, facing, "west"), latch, mode), Block.UPDATE_CLIENTS);
                var fx = RoomClimates.effectsAt(level, at);
                h.assertTrue(fx.enclosed() && fx.ventilation().crossDraft() == mode.startsWith("open"), mode);
            }
        } finally {
            TestRooms.clear(level, o);
        }
        h.succeed();
    }
}
