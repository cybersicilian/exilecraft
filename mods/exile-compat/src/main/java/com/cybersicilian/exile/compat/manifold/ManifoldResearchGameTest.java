package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Research on the engine (#1145): brass kits put into a lab through its item edge (what a Create funnel at the end of
 * the kit line does) finish a technology, and its unlock becomes a pattern the whole world knows. Run with
 * {@code ./gradlew :exile-compat:runGameTestServer -PwithManifold}; without Manifold and Exile Core it passes as
 * skipped and its body ({@link ManifoldResearchChecks}) is never loaded.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ManifoldResearchGameTest {
    private ManifoldResearchGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void brassKitsInALabTeachTheWorldAPattern(GameTestHelper helper) {
        if (!CompatPatch.MANIFOLD_RESEARCH.active()) {
            helper.succeed();
            return;
        }
        ManifoldResearchChecks.brassKitsInALabTeachTheWorldAPattern(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void ledgerQueuesResearchAndShowsUnitsRiseAsLabEatsKits(GameTestHelper helper) {
        if (!CompatPatch.MANIFOLD_RESEARCH.active()) {
            helper.succeed();
            return;
        }
        ManifoldResearchChecks.ledgerQueuesResearchAndShowsUnitsRiseAsLabEatsKits(helper);
    }
}
