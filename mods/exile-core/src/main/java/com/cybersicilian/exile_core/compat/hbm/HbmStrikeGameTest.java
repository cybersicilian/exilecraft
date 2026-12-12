package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Claimed ground in a crater (#3401, the pack's half of slice 5): a town claim inside a small crater stands as an
 * island while the stone round it goes, and takes a tenth of the fallout. Without the port it passes as skipped and its
 * body ({@link HbmStrikeChecks}) is never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HbmStrikeGameTest {
    private HbmStrikeGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 300, batch = "hbm_strike")
    public static void aTownClaimStandsAsAnIslandInACrater(GameTestHelper h) {
        if (ModList.get().isLoaded("hbm")) HbmStrikeChecks.island(h);
        else h.succeed();
    }
}
