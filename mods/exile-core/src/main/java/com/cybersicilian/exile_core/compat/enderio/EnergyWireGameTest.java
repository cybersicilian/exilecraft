package com.cybersicilian.exile_core.compat.enderio;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The four energy wire colours share one tile and never join; a facade takes a block's look at the bench. Ender IO is
 * in Core's dev run only with {@code -PwithEnderIO}; without it these pass as skipped, and the bodies
 * ({@link EnergyWireChecks}, which name Ender IO's classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class EnergyWireGameTest {
    private EnergyWireGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.ENDERIO)) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void fourColoursShareOneTile(GameTestHelper helper) {
        if (!skipped(helper)) EnergyWireChecks.fourColoursShareOneTile(helper);
    }

    @GameTest(template = "empty")
    public static void coloursNeverJoin(GameTestHelper helper) {
        if (!skipped(helper)) EnergyWireChecks.coloursNeverJoin(helper);
    }

    @GameTest(template = "empty")
    public static void facadeTakesABlocksLook(GameTestHelper helper) {
        if (!skipped(helper)) EnergyWireChecks.facadeTakesABlocksLook(helper);
    }
}
