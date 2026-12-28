package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomExposure;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.campfire.SaltPanBlock;
import com.cybersicilian.exile_core.gametest.TestRooms;
import com.cybersicilian.exile_core.lumber.CuredWood;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CombinedClimateGameTest {
    private CombinedClimateGameTest() {}

    private static void pans(ServerLevel level, BlockPos o, boolean wet) {
        var pan = CampfireRegistry.SALT_PAN.get().defaultBlockState()
                .setValue(SaltPanBlock.WATER, wet ? 3 : 0).setValue(SaltPanBlock.SALT, wet ? 0 : 6);
        for (int x = 1; x <= 3; x++) for (int z = 2; z <= 3; z++)
            level.setBlockAndUpdate(o.offset(x, 1, z), pan);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void steamThenSaltChangesTheSameRoom(GameTestHelper h) {
        var level = h.getLevel();
        var o = h.absolutePos(new BlockPos(1, 1, 1));
        var seed = o.offset(1, 1, 1);
        var plank = seed.below();
        var cured = plank.east();
        var bare = cured.east();
        try {
            TestRooms.stoneBox(level, o);
            for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++)
                level.setBlock(o.offset(x, 4, z), Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            pans(level, o, true);
            level.setBlockAndUpdate(plank, Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(cured, CuredWood.PLANKS.get().defaultBlockState());
            level.setBlockAndUpdate(bare, Blocks.COPPER_BLOCK.defaultBlockState());
            Block rotten = RoomWeathering.rotten(level.getBlockState(plank));
            int timber = (DampExposure.Material.TIMBER.minutes(plank.asLong()) + 1) / 2;
            int copper = (DampExposure.Material.COPPER.minutes(bare.asLong()) + 1) / 2;
            int count = Math.max(timber, copper);
            for (int i = 1; i <= count; i++) {
                h.assertTrue(DampRooms.pulse(level, seed, i * DampExposure.INTERVAL), "closed steam room");
                if (i < timber) h.assertTrue(level.getBlockState(plank).is(Blocks.OAK_PLANKS), "no early rot");
                if (i == timber) {
                    h.assertTrue(level.getBlockState(plank).is(rotten == Blocks.AIR ? Blocks.OAK_PLANKS : rotten),
                            "double rot rate where Spawn supplies rotten timber");
                    // Keep the floor closed if copper needs more pulses than this board needs to crumble.
                    level.setBlockAndUpdate(plank, Blocks.STONE.defaultBlockState());
                }
                if (i == copper) h.assertTrue(level.getBlockState(bare).is(Blocks.EXPOSED_COPPER), "hot damp oxidation");
            }
            h.assertTrue(level.getBlockState(cured).is(CuredWood.PLANKS.get()), "cured plank survives steam");
            pans(level, o, false);
            for (int i = 1; i <= 2; i++) {
                long now = (count + i) * DampExposure.INTERVAL;
                h.assertTrue(DampRooms.pulse(level, seed, now), "same room, dry heat");
                h.assertTrue(DryWeathering.rating(level, cured, 20, now) == (i == 1 ? 20 : 60), "dry heat risk");
                h.assertTrue(level.getBlockState(cured).is(CuredWood.PLANKS.get()), "no spontaneous ignition");
            }
            h.succeed();
        } finally {
            TestRooms.clear(level, o);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "rooms")
    public static void freezingPreservesProgressAndASealStopsSteam(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(1, 1, 1));
        var steam = RoomExposure.of(true, new RoomClimate.Reading(32, .9));
        var frost = RoomExposure.of(true, new RoomClimate.Reading(-5, .9));
        level.setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState());
        h.assertTrue(TimberSeal.seal(level, p), "sealed oak");
        var bale = p.east();
        level.setBlockAndUpdate(bale, Blocks.HAY_BLOCK.defaultBlockState());
        for (int i = 1; i <= 40; i++) {
            RoomWeathering.weather(level, p, i * DampExposure.INTERVAL, steam);
            RoomWeathering.weather(level, bale, i * DampExposure.INTERVAL, i == 1 ? steam : frost);
        }
        h.assertTrue(level.getBlockState(p).is(Blocks.OAK_PLANKS), "seal survives steam");
        h.assertTrue(level.getBlockState(bale).is(Blocks.HAY_BLOCK), "frozen bale stays sound");
        h.succeed();
    }
}
