package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.SaltLine;
import com.cybersicilian.exile_core.pollution.PollutionService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Backlash (#2507): an unsteadied apparatus craft adds air to its chunk; a ring of salt lines takes all of it. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BacklashGameTest {
    private BacklashGameTest() {}

    @GameTest(template = "empty")
    public static void bareWorkingLeavesBacklash(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        double before = PollutionService.INSTANCE.airAt(level, at);
        double added = Backlash.working(level, at);
        helper.assertTrue(added == Backlash.WORKING, "a bare craft adds " + Backlash.WORKING + ", added " + added);
        helper.assertTrue(PollutionService.INSTANCE.airAt(level, at) >= before + Backlash.WORKING - 1e-6, "the chunk's air rose");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void saltRingSteadiesTheWorking(GameTestHelper helper) {
        BlockPos centre = new BlockPos(2, 1, 2);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos at = centre.offset(dx, 0, dz);
                helper.setBlock(at.below(), Blocks.STONE);
                helper.setBlock(at, SaltLine.BLOCK.get());
            }
        }
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(centre);
        helper.assertTrue(Backlash.salted(level, abs), "eight salt lines round the spot make a ring");
        helper.assertTrue(Backlash.working(level, abs) == 0, "a salted craft adds no Backlash");
        helper.succeed();
    }
}
