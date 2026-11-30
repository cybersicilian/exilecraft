package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Manifold pollution bridge (#1145): engine pollution lands in Exile Core's air, in chunks nothing has loaded.
 * Run with {@code ./gradlew :exile-compat:runGameTestServer -PwithManifold}; without Manifold and Exile Core these
 * pass as skipped and the bodies ({@link ManifoldAirChecks}, which name their classes) are never loaded.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ManifoldAirGameTest {
    private ManifoldAirGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        if (CompatPatch.MANIFOLD_POLLUTION.active()) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void emittedPollutionLandsInAnUnloadedChunk(GameTestHelper helper) {
        if (!skipped(helper)) ManifoldAirChecks.emittedPollutionLandsInAnUnloadedChunk(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMachineFarAwayPollutesItsChunk(GameTestHelper helper) {
        if (!skipped(helper)) ManifoldAirChecks.aMachineFarAwayPollutesItsChunk(helper);
    }
}
