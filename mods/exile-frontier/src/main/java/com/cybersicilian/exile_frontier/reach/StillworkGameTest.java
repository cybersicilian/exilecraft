package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Stillwork Reach (#3302): rotation-only rule, Keeper Hall, Tensium Ore, and 3 mobs. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StillworkGameTest {
    private StillworkGameTest() {}

    @GameTest(template = "empty")
    public static void stillworkRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(StillworkRule.machineRate(level, false) == 1.0, "overworld runs off-rule machines at full rate");
        h.assertTrue(StillworkRule.machineRate(level, true) == 1.0, "kinetic machines run at full rate");
        h.assertTrue(StillworkRule.OFF_RULE_RATE == 0.25, "Stillwork soft gate is 1/4 rate");

        BlockPos center = h.absolutePos(new BlockPos(14, 2, 14));
        ReachHalls.buildStillworkHall(level, center);
        h.assertTrue(level.getBlockState(center).is(ReachRegistry.TENSIUM_ORE.get()),
                "central escapement dais sits on Tensium Ore");

        h.assertTrue(ReachRegistry.TENSIUM_INGOT.get() != null, "Tensium Ingot registered");
        h.assertTrue(ReachFauna.BRASS_DRONE.get().create(level) != null, "Brass Drone spawns");
        h.assertTrue(ReachFauna.PENDULUM_STALKER.get().create(level) != null, "Pendulum Stalker spawns");
        h.assertTrue(ReachFauna.GEAR_RAIDER.get().create(level) != null, "Gear Raider spawns");
        h.succeed();
    }
}
