package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomExposure;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.campfire.SaltPanBlock;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.lumber.CuredWood;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DryRoomsGameTest {
    private DryRoomsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void dryAirOnlyReachesTheRoomSurface(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos mud = o.offset(1, 0, 1), roots = mud.east(), sponge = roots.east();
        try {
            TestRooms.stoneBox(level, o);
            var pan = CampfireRegistry.SALT_PAN.get().defaultBlockState().setValue(SaltPanBlock.SALT, 6);
            for (int x = 1; x <= 3; x++) level.setBlockAndUpdate(o.offset(x, 1, 3), pan);
            for (BlockPos at : Set.of(mud, o)) level.setBlockAndUpdate(at, Blocks.MUD.defaultBlockState());
            level.setBlockAndUpdate(roots, Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState());
            level.setBlockAndUpdate(sponge, Blocks.WET_SPONGE.defaultBlockState());
            for (int i = 1; i <= 20; i++) {
                h.assertTrue(DampRooms.pulse(level, mud.above(), i * DampExposure.INTERVAL), "salt keeps the room parched");
            }
            h.assertTrue(level.getBlockState(mud).is(Blocks.DIRT), "exposed mud becomes dirt");
            h.assertTrue(level.getBlockState(roots).is(Blocks.MANGROVE_ROOTS), "roots remain");
            h.assertTrue(level.getBlockState(sponge).is(Blocks.SPONGE), "sponge dries");
            h.assertTrue(level.getBlockState(o).is(Blocks.MUD), "hidden corner stays muddy");
            level.removeBlock(mud.above(4), false);
            h.assertTrue(!DampRooms.pulse(level, mud.above(), 21 * DampExposure.INTERVAL), "open roof ends exposure");
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void fireNeedsDryFuelAndMossKeepsItsShape(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(1, 1, 1));
        var stairs = Blocks.MOSSY_STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        var fuel = java.util.List.of(Blocks.OAK_PLANKS, CuredWood.PLANKS.get(), Blocks.WHITE_WOOL, Blocks.HAY_BLOCK);
        var surface = new java.util.HashSet<BlockPos>();
        for (int i = 0; i < fuel.size(); i++) {
            level.setBlockAndUpdate(p.east(i), fuel.get(i).defaultBlockState());
            surface.add(p.east(i));
        }
        BlockPos wet = p.south(), dry = wet.east();
        level.setBlockAndUpdate(wet, stairs.setValue(StairBlock.WATERLOGGED, true));
        level.setBlockAndUpdate(dry, stairs);
        surface.add(wet);
        surface.add(dry);
        long now = 24L * DampExposure.INTERVAL;
        var parched = RoomExposure.of(true, new RoomClimate.Reading(20, .1));
        for (int i = 23; i >= 0; i--) DryWeathering.apply(level, surface, now - i * DampExposure.INTERVAL, parched);
        for (int i = 0; i < fuel.size(); i++) {
            BlockPos at = p.east(i);
            var state = level.getBlockState(at);
            h.assertTrue(state.is(RoomWeathering.tag("dry_fuels")), "fuel tag for " + state);
            int burn = state.getFlammability(level, at, Direction.UP);
            int spread = state.getFireSpreadSpeed(level, at, Direction.UP);
            h.assertTrue(burn > 0 && DryWeathering.rating(level, at, burn, now) > burn, "increased burn odds for " + state);
            h.assertTrue(spread > 0 && DryWeathering.rating(level, at, spread, now) > spread, "spread around " + state);
            h.assertTrue(DryWeathering.rating(level, at, burn, now + 1500) == burn, "risk expires");
            h.assertTrue(DryWeathering.odds(level, at, state, 0) == 0, "never override immunity");
        }
        level.setBlockAndUpdate(p, Blocks.BIRCH_PLANKS.defaultBlockState());
        h.assertTrue(DryWeathering.rating(level, p, 20, now) == 20, "new wood is fresh");
        h.assertTrue(level.getBlockState(wet).is(Blocks.MOSSY_STONE_BRICK_STAIRS), "wet stair keeps moss");
        h.assertTrue(level.getBlockState(dry).is(Blocks.STONE_BRICK_STAIRS)
                && level.getBlockState(dry).getValue(StairBlock.FACING) == Direction.EAST, "dry stair keeps direction");
        h.succeed();
    }
}
