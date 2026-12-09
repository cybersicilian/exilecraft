package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Machine upgrades on Manifold's and Satiscraftory's machines (#2408): a brass speed upgrade against a machine's block
 * gives it a site pace. Run with {@code -PwithManifold}; without Manifold and Exile Core this passes as skipped and the
 * body ({@link ManifoldPaceChecks}, which names their classes) is never loaded.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ManifoldPaceGameTest {
    private ManifoldPaceGameTest() {}

    @GameTest(template = "empty")
    public static void aSpeedUpgradeGivesASitePace(GameTestHelper helper) {
        if (CompatPatch.MANIFOLD_PACE.active()) ManifoldPaceChecks.aSpeedUpgradeGivesASitePace(helper);
        else helper.succeed();
    }
}
