package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Salt licks (#787): a grazer finds the lick on the ground round it, and it goes only at dawn and dusk. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SaltLickGameTest {
    private SaltLickGameTest() {}

    @GameTest(template = "empty", batch = "salt_lick")
    public static void grazerFindsTheLickOnTheGround(GameTestHelper h) {
        BlockPos lick = new BlockPos(6, 1, 4);
        h.setBlock(lick, Blocks.CALCITE);
        BlockPos found = SaltLicks.findLick(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)));
        h.assertTrue(h.absolutePos(lick).equals(found), "found " + found + ", expected the calcite at " + h.absolutePos(lick));
        h.assertTrue(SaltLicks.atDawnOrDusk(23500) && SaltLicks.atDawnOrDusk(500) && SaltLicks.atDawnOrDusk(12500),
                "dawn and dusk are lick times");
        h.assertFalse(SaltLicks.atDawnOrDusk(6000) || SaltLicks.atDawnOrDusk(18000), "noon and midnight are not");
        h.succeed();
    }
}
