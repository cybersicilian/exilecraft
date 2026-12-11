package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Glassmelt Reach (#3301): cooling check, Keeper Hall, Pyrrhium hearth, and 3 mobs. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GlassmeltGameTest {
    private GlassmeltGameTest() {}

    @GameTest(template = "empty")
    public static void glassmeltRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos probe = h.absolutePos(new BlockPos(2, 2, 2));
        h.assertTrue(GlassmeltRule.machineRate(level, probe) == 1.0, "overworld runs at full rate");
        h.assertFalse(GlassmeltRule.isCooled(level, probe), "dry spot is uncooled");
        level.setBlock(probe.east(), Blocks.BLUE_ICE.defaultBlockState(), 2);
        h.assertTrue(GlassmeltRule.isCooled(level, probe), "blue ice cools adjacent machines");

        BlockPos center = h.absolutePos(new BlockPos(14, 2, 14));
        ReachHalls.buildGlassmeltHall(level, center);
        h.assertTrue(level.getBlockState(center).is(ReachRegistry.PYRRHIUM_ORE.get()),
                "central crucible hearth sits on Pyrrhium Ore");

        h.assertTrue(ReachFauna.SLAGSHELL.get().create(level) != null, "Slagshell spawns");
        h.assertTrue(ReachFauna.KILN_STALKER.get().create(level) != null, "Kiln Stalker spawns");
        h.assertTrue(ReachFauna.SLAG_RAIDER.get().create(level) != null, "Slag Raider spawns");
        h.succeed();
    }
}
