package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Strikefields Reach (#3299): rule rate, Keeper's Hall, Fulgurium registry, and 3 mobs. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StrikefieldsGameTest {
    private StrikefieldsGameTest() {}

    @GameTest(template = "empty")
    public static void strikefieldsRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(StrikefieldsRule.machineRate(level) == 1.0, "overworld runs at full rate");

        BlockPos center = h.absolutePos(new BlockPos(14, 2, 14));
        ReachHalls.buildStrikefieldsHall(level, center);
        h.assertTrue(level.getBlockState(center).is(ReachRegistry.FULGURIUM_ORE.get()),
                "central discharge plinth sits on Fulgurium Ore");
        h.assertTrue(level.getBlockState(center.above(2)).is(Blocks.LIGHTNING_ROD),
                "central plinth is topped by a lightning rod");

        h.assertTrue(ReachFauna.COIL_GRAZER.get().create(level) != null, "Coil Grazer spawns");
        h.assertTrue(ReachFauna.ARC_STALKER.get().create(level) != null, "Arc Stalker spawns");
        h.assertTrue(ReachFauna.SPIRE_RAIDER.get().create(level) != null, "Spire Raider spawns");
        h.succeed();
    }
}
