package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Long Noon Reach (#3300): soft light rule, Keeper's Hall, mirror check, and 3 mobs. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LongNoonGameTest {
    private LongNoonGameTest() {}

    @GameTest(template = "empty")
    public static void longNoonRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(LongNoonRule.machineRate(level) == 1.0, "overworld runs at full rate");
        h.assertTrue(LongNoonRule.isMirror(Blocks.BEACON.defaultBlockState()), "beacon acts as noon reflector");
        h.assertTrue(LongNoonRule.isMirror(Blocks.END_ROD.defaultBlockState()), "end rod acts as noon reflector");

        BlockPos center = h.absolutePos(new BlockPos(14, 2, 14));
        ReachHalls.buildLongNoonHall(level, center);
        h.assertTrue(level.getBlockState(center).is(ReachRegistry.PRISMIUM_ORE.get()),
                "central choir dais sits on Prismium Ore");
        h.assertTrue(level.getBlockState(center.above(2)).is(Blocks.BEACON),
                "central dais is topped by a beacon");

        h.assertTrue(ReachFauna.PRISM_GRAZER.get().create(level) != null, "Prism Grazer spawns");
        h.assertTrue(ReachFauna.GLINT_HUNTER.get().create(level) != null, "Glint Hunter spawns");
        h.assertTrue(ReachFauna.MIRROR_RAIDER.get().create(level) != null, "Mirror Raider spawns");
        h.succeed();
    }
}
