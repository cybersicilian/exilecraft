package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A recorded giant tree is felled, once, when the last log of its foot goes (#71): every earlier foot log and any log
 * above the foot answers 0, the last foot log answers the tree's worth, and the record is gone after.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GiantTreesGameTest {
    private GiantTreesGameTest() {}

    @GameTest(template = "empty")
    public static void lastFootLogFellsTheTreeOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos above = base.above();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) level.setBlockAndUpdate(base.offset(dx, 0, dz), Blocks.OAK_LOG.defaultBlockState());
        }
        level.setBlockAndUpdate(above, Blocks.OAK_LOG.defaultBlockState());
        GiantTrees.grown(level, base, 1, 5, 40);
        int worth = GiantTrees.logsWorth(5, 40);
        helper.assertTrue(worth == 50, "a 5-wide, 40-tall tree should be worth 50 logs, not " + worth);
        helper.assertTrue(GiantTrees.felled(level, above) == 0, "a log above the foot felled the tree");
        int paid = 0, cuts = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = base.offset(dx, 0, dz);
                int got = GiantTrees.felled(level, p);
                level.removeBlock(p, false);
                if (++cuts < 9) helper.assertTrue(got == 0, "foot log " + cuts + " of 9 felled the tree");
                paid += got;
            }
        }
        helper.assertTrue(paid == worth, "the last foot log paid " + paid + ", not " + worth);
        level.setBlockAndUpdate(base, Blocks.OAK_LOG.defaultBlockState());
        helper.assertTrue(GiantTrees.felled(level, base) == 0, "a felled tree paid a second time");
        helper.succeed();
    }
}
