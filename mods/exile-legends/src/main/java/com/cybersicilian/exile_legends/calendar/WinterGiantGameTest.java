package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile.rules.SeasonalGiants;
import com.cybersicilian.exile.rules.SeasonalGiants.Hemisphere;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest for seasonal Winter Giants (#3381): one-per-winter-per-hemisphere persistence and built-wall smashing.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WinterGiantGameTest {
    private WinterGiantGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void smashesBuiltWallAndTracksHemisphereWinterClaims(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WinterGiants.WinterGiantData data = WinterGiants.WinterGiantData.get(level.getServer());
        data.clearForTest();

        long cycle = SeasonalGiants.winterCycle(130L, Hemisphere.NORTH);
        data.markClaimed(Hemisphere.NORTH, cycle);
        helper.assertTrue(data.hasClaimed(Hemisphere.NORTH, cycle), "north winter cycle recorded");
        helper.assertFalse(data.hasClaimed(Hemisphere.SOUTH, cycle), "south winter cycle stays open independently");

        BlockPos target = helper.absolutePos(new BlockPos(6, 2, 1));
        BlockPos wallBase = helper.absolutePos(new BlockPos(3, 2, 1));
        level.setBlockAndUpdate(wallBase, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(wallBase.above(), Blocks.OAK_PLANKS.defaultBlockState());

        WinterGiantEntity giant = helper.spawn(WinterGiants.WINTER_GIANT.get(), new BlockPos(1, 2, 1));
        try {
            giant.setTownTarget(target);
            boolean smashed = giant.smashAhead(level, target);
            helper.assertTrue(smashed, "winter giant must smash built wall in front of it");
            helper.assertTrue(level.getBlockState(wallBase).isAir() || level.getBlockState(wallBase.above()).isAir(),
                    "built oak planks must be broken");
            helper.succeed();
        } finally {
            giant.discard();
            data.clearForTest();
        }
    }
}
