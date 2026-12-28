package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.IndoorClimate;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.campfire.SaltPanBlock;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_core.lumber.Sawing;
import com.cybersicilian.exile_core.world.RoomSummaries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SaunaGameTest {
    private SaunaGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void aStoveAndBenchMakeHeatAndSteam(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos pan = o.offset(1, 1, 1), bench = o.offset(3, 1, 2), here = o.offset(2, 1, 2);
        try {
            TestRooms.stoneBox(level, o);
            level.setBlockAndUpdate(pan.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(bench, CuredWood.STAIRS.get().defaultBlockState());
            var stove = CampfireRegistry.SALT_PAN.get().defaultBlockState().setValue(SaltPanBlock.SALT, 5);
            var outside = new RoomClimate.Outdoor(20, .5);
            for (int water : new int[]{0, 3}) {
                level.setBlockAndUpdate(pan, stove.setValue(SaltPanBlock.WATER, water));
                var room = RoomSummaries.around(level, here);
                h.assertTrue(room != null && room.trait(IndoorClimate.STOVE) == 1 && room.count("seat") == 1,
                        "one stove and one stair bench");
                var air = RoomClimate.read(room.climate(), outside, 0);
                h.assertTrue(Sauna.mode(room, air) == (water == 0 ? IndoorClimate.Session.HEAT : IndoorClimate.Session.STEAM),
                        "the pan switches a hot room between dry heat and steam");
            }
            level.setBlockAndUpdate(pan.below(), Blocks.STONE.defaultBlockState());
            h.assertTrue(RoomSummaries.around(level, here).trait(IndoorClimate.STOVE) == 0, "an unheated pan is no stove");
        } finally {
            TestRooms.clear(level, o);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void curedJoinerySurvivesMossAndPatina(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos start = h.absolutePos(new BlockPos(1, 1, 1));
        var planks = Sawing.handPlanks(level, new ItemStack(CuredWood.LOG.get()));
        h.assertTrue(planks.is(CuredWood.PLANKS.get().asItem()), "the saw keeps the cure");
        var stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        var blocks = java.util.List.of(CuredWood.STAIRS.get().defaultBlockState(), stair, Blocks.COPPER_BLOCK.defaultBlockState(),
                Blocks.WAXED_COPPER_BLOCK.defaultBlockState(), Blocks.HAY_BLOCK.defaultBlockState());
        for (int i = 0; i < blocks.size(); i++) {
            var at = start.offset(i % 3, 0, i / 3);
            level.setBlockAndUpdate(at, blocks.get(i));
            for (int minute = 1; minute <= 40; minute++) RoomWeathering.weather(level, at, minute * DampExposure.INTERVAL);
        }
        h.assertTrue(level.getBlockState(start).is(CuredWood.STAIRS.get()), "cured bench needs no oil");
        var moss = level.getBlockState(start.east());
        h.assertTrue(moss.is(Blocks.MOSSY_STONE_BRICK_STAIRS) && moss.getValue(StairBlock.FACING) == Direction.EAST,
                "the moss keeps the stair and its direction");
        h.assertTrue(!level.getBlockState(start.east(2)).is(Blocks.COPPER_BLOCK), "bare copper changes");
        h.assertTrue(level.getBlockState(start.south()).is(Blocks.WAXED_COPPER_BLOCK), "wax protects copper");
        var compost = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.parse("farmersdelight:organic_compost"));
        h.assertTrue(level.getBlockState(start.south().east()).is(compost == Blocks.AIR ? Blocks.HAY_BLOCK : compost),
                "a bale composts only when organic compost is available");
        h.succeed();
    }
}
